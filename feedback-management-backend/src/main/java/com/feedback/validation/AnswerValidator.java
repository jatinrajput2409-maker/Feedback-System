package com.feedback.validation;

import com.feedback.dto.request.AnswerRequest;
import com.feedback.dto.request.FeedbackSubmissionRequest;
import com.feedback.entity.FeedbackOption;
import com.feedback.entity.FeedbackQuestion;
import com.feedback.enums.QuestionType;
import com.feedback.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Validates and normalizes public feedback submissions against the stored question definitions.
 * Rating answers (STAR_RATING and NUMBER_RATING) are normalized to a 1..5 scale in ratingValue.
 */
@Component
public class AnswerValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public record ValidatedAnswer(
            UUID questionId,
            String answerText,
            Double numericValue,
            Double ratingValue,
            String selectedOptionIds
    ) {
    }

    public record ValidationResult(
            String respondentName,
            String respondentEmail,
            boolean anonymous,
            List<ValidatedAnswer> answers,
            Double averageRating
    ) {
    }

    public ValidationResult validate(FeedbackSubmissionRequest request, List<FeedbackQuestion> questions, boolean allowAnonymous) {
        List<String> errors = new ArrayList<>();

        String name = trimToNull(request.respondentName());
        String email = trimToNull(request.respondentEmail());
        if (name != null && name.length() > 150) {
            errors.add("Respondent name must be at most 150 characters.");
        }
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
            if (email.length() > 150 || !EMAIL_PATTERN.matcher(email).matches()) {
                errors.add("Respondent email is not valid.");
            }
        }
        if (!allowAnonymous) {
            if (name == null) {
                errors.add("Respondent name is required for this feedback form.");
            }
            if (email == null) {
                errors.add("Respondent email is required for this feedback form.");
            }
        }
        boolean anonymous = name == null && email == null;

        Map<UUID, FeedbackQuestion> questionById = new LinkedHashMap<>();
        for (FeedbackQuestion question : questions) {
            questionById.put(question.getId(), question);
        }

        Map<UUID, AnswerRequest> answersByQuestion = new LinkedHashMap<>();
        if (request.answers() != null) {
            for (AnswerRequest answer : request.answers()) {
                if (answer == null || answer.questionId() == null) {
                    errors.add("Each answer must contain a questionId.");
                    continue;
                }
                FeedbackQuestion question = questionById.get(answer.questionId());
                if (question == null) {
                    errors.add("An answer refers to a question that does not belong to this feedback form.");
                    continue;
                }
                if (answersByQuestion.putIfAbsent(answer.questionId(), answer) != null) {
                    errors.add("Duplicate answer for question \"" + abbreviate(question.getQuestionText(), 80) + "\".");
                }
            }
        }

        List<ValidatedAnswer> validatedAnswers = new ArrayList<>();
        List<Double> ratings = new ArrayList<>();
        for (FeedbackQuestion question : questions) {
            AnswerRequest answer = answersByQuestion.get(question.getId());
            ValidatedAnswer validated = validateSingle(question, answer, errors);
            if (validated != null) {
                validatedAnswers.add(validated);
                if (validated.ratingValue() != null) {
                    ratings.add(validated.ratingValue());
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join(" ", errors));
        }

        Double averageRating = ratings.isEmpty()
                ? null
                : round2(ratings.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

        return new ValidationResult(name, email, anonymous, validatedAnswers, averageRating);
    }

    private ValidatedAnswer validateSingle(FeedbackQuestion question, AnswerRequest answer, List<String> errors) {
        QuestionType type = question.getQuestionType();
        String label = "\"" + abbreviate(question.getQuestionText(), 80) + "\"";
        boolean required = question.isRequired();

        if (answer == null) {
            if (required) {
                errors.add("An answer is required for question " + label + ".");
            }
            return null;
        }

        switch (type) {
            case SHORT_TEXT, LONG_TEXT -> {
                String text = trimToNull(answer.answerText());
                if (text == null) {
                    if (required) {
                        errors.add("An answer is required for question " + label + ".");
                    }
                    return null;
                }
                int min = question.getMinLength() != null ? question.getMinLength() : 0;
                int max = question.getMaxLength() != null
                        ? question.getMaxLength()
                        : (type == QuestionType.SHORT_TEXT ? 255 : 5000);
                if (text.length() < min) {
                    errors.add("Answer for question " + label + " must be at least " + min + " characters.");
                    return null;
                }
                if (text.length() > max) {
                    errors.add("Answer for question " + label + " must be at most " + max + " characters.");
                    return null;
                }
                if (question.getValidationPattern() != null && !question.getValidationPattern().isBlank()) {
                    try {
                        if (!Pattern.compile(question.getValidationPattern()).matcher(text).matches()) {
                            errors.add("Answer for question " + label + " has an invalid format.");
                            return null;
                        }
                    } catch (PatternSyntaxException ex) {
                        errors.add("Question " + label + " has an invalid validation pattern.");
                        return null;
                    }
                }
                return new ValidatedAnswer(question.getId(), text, null, null, null);
            }
            case EMAIL -> {
                String text = trimToNull(answer.answerText());
                if (text == null) {
                    if (required) {
                        errors.add("An answer is required for question " + label + ".");
                    }
                    return null;
                }
                text = text.toLowerCase(Locale.ROOT);
                if (text.length() > 254 || !EMAIL_PATTERN.matcher(text).matches()) {
                    errors.add("A valid email address is required for question " + label + ".");
                    return null;
                }
                return new ValidatedAnswer(question.getId(), text, null, null, null);
            }
            case DATE -> {
                String text = trimToNull(answer.answerText());
                if (text == null) {
                    if (required) {
                        errors.add("An answer is required for question " + label + ".");
                    }
                    return null;
                }
                try {
                    LocalDate parsed = LocalDate.parse(text);
                    return new ValidatedAnswer(question.getId(), parsed.toString(), null, null, null);
                } catch (DateTimeParseException ex) {
                    errors.add("A valid date (YYYY-MM-DD) is required for question " + label + ".");
                    return null;
                }
            }
            case YES_NO -> {
                String text = trimToNull(answer.answerText());
                if (text == null) {
                    if (required) {
                        errors.add("An answer is required for question " + label + ".");
                    }
                    return null;
                }
                String normalized;
                if (text.equalsIgnoreCase("yes") || text.equalsIgnoreCase("true")) {
                    normalized = "Yes";
                } else if (text.equalsIgnoreCase("no") || text.equalsIgnoreCase("false")) {
                    normalized = "No";
                } else {
                    errors.add("Answer for question " + label + " must be Yes or No.");
                    return null;
                }
                return new ValidatedAnswer(question.getId(), normalized, null, null, null);
            }
            case MULTIPLE_CHOICE, DROPDOWN -> {
                List<UUID> selectedIds = answer.selectedOptionIds();
                if (selectedIds == null || selectedIds.isEmpty()) {
                    String text = trimToNull(answer.answerText());
                    FeedbackOption matched = text == null ? null : findOptionByText(question, text);
                    if (matched == null) {
                        if (required) {
                            errors.add("An option must be selected for question " + label + ".");
                        }
                        return null;
                    }
                    return new ValidatedAnswer(question.getId(), matched.getOptionText(), null, null, matched.getId().toString());
                }
                if (selectedIds.size() > 1) {
                    errors.add("Only one option may be selected for question " + label + ".");
                    return null;
                }
                FeedbackOption option = findOptionById(question, selectedIds.get(0));
                if (option == null) {
                    errors.add("Selected option does not belong to question " + label + ".");
                    return null;
                }
                return new ValidatedAnswer(question.getId(), option.getOptionText(), null, null, option.getId().toString());
            }
            case CHECKBOX -> {
                List<UUID> selectedIds = answer.selectedOptionIds();
                if (selectedIds == null || selectedIds.isEmpty()) {
                    if (required) {
                        errors.add("At least one option must be selected for question " + label + ".");
                    }
                    return null;
                }
                Set<UUID> uniqueIds = new LinkedHashSet<>(selectedIds);
                if (uniqueIds.size() != selectedIds.size()) {
                    errors.add("Duplicate options selected for question " + label + ".");
                    return null;
                }
                List<FeedbackOption> selectedOptions = new ArrayList<>();
                for (UUID optionId : uniqueIds) {
                    FeedbackOption option = findOptionById(question, optionId);
                    if (option == null) {
                        errors.add("Selected option does not belong to question " + label + ".");
                        return null;
                    }
                    selectedOptions.add(option);
                }
                int min = question.getMinSelections() != null
                        ? question.getMinSelections()
                        : (required ? 1 : 0);
                int max = question.getMaxSelections() != null
                        ? question.getMaxSelections()
                        : question.getOptions().size();
                if (selectedOptions.size() < min) {
                    errors.add("Select at least " + min + " option(s) for question " + label + ".");
                    return null;
                }
                if (selectedOptions.size() > max) {
                    errors.add("Select at most " + max + " option(s) for question " + label + ".");
                    return null;
                }
                String labels = selectedOptions.stream().map(FeedbackOption::getOptionText).collect(Collectors.joining(", "));
                String csv = selectedOptions.stream().map(option -> option.getId().toString()).collect(Collectors.joining(","));
                return new ValidatedAnswer(question.getId(), labels, null, null, csv);
            }
            case STAR_RATING, NUMBER_RATING -> {
                Double value = answer.numericValue();
                if (value == null) {
                    String text = trimToNull(answer.answerText());
                    if (text != null) {
                        try {
                            value = Double.parseDouble(text);
                        } catch (NumberFormatException ignored) {
                            // handled below as a missing value
                        }
                    }
                }
                if (value == null) {
                    if (required) {
                        errors.add("A numeric rating is required for question " + label + ".");
                    }
                    return null;
                }
                if (value.isNaN() || value.isInfinite()) {
                    errors.add("Rating for question " + label + " must be a number.");
                    return null;
                }
                int min = question.getMinValue() != null
                        ? question.getMinValue()
                        : (type == QuestionType.STAR_RATING ? 1 : 0);
                int max = question.getMaxValue() != null
                        ? question.getMaxValue()
                        : (type == QuestionType.STAR_RATING ? 5 : 10);
                if (value < min || value > max) {
                    errors.add("Rating for question " + label + " must be between " + min + " and " + max + ".");
                    return null;
                }
                if (type == QuestionType.STAR_RATING && value != Math.rint(value)) {
                    errors.add("Star rating for question " + label + " must be a whole number.");
                    return null;
                }
                double normalized = 1.0 + ((value - min) * 4.0 / (max - min));
                normalized = Math.round(normalized * 100.0) / 100.0;
                String display = value == Math.rint(value)
                        ? String.valueOf(value.intValue())
                        : String.valueOf(round2(value));
                return new ValidatedAnswer(question.getId(), display, value, normalized, null);
            }
            default -> {
                return null;
            }
        }
    }

    private FeedbackOption findOptionById(FeedbackQuestion question, UUID optionId) {
        if (optionId == null) {
            return null;
        }
        return question.getOptions().stream()
                .filter(option -> option.getId().equals(optionId))
                .findFirst()
                .orElse(null);
    }

    private FeedbackOption findOptionByText(FeedbackQuestion question, String text) {
        return question.getOptions().stream()
                .filter(option -> option.getOptionText().equalsIgnoreCase(text))
                .findFirst()
                .orElse(null);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String abbreviate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...";
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
