package com.feedback.validation;

import com.feedback.dto.request.QuestionOptionRequest;
import com.feedback.dto.request.QuestionRequest;
import com.feedback.enums.QuestionType;
import com.feedback.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Validates a question definition against its type and returns a normalized copy
 * with type-specific defaults applied (for example STAR_RATING defaults to 1..5).
 */
@Component
public class QuestionValidator {

    private static final int MAX_TEXT_LENGTH = 10000;
    private static final int MAX_OPTION_LENGTH = 255;
    private static final int MAX_RATING_SPAN = 1000;

    public QuestionRequest validateAndNormalize(QuestionRequest request) {
        QuestionType type = request.questionType();
        List<QuestionOptionRequest> rawOptions = request.options() == null ? List.of() : request.options();
        boolean required = request.required() == null || request.required();
        String pattern = trimToNull(request.validationPattern());

        Integer minLength = null;
        Integer maxLength = null;
        Integer minValue = null;
        Integer maxValue = null;
        Integer minSelections = null;
        Integer maxSelections = null;
        List<QuestionOptionRequest> normalizedOptions = new ArrayList<>();

        if (type.isOptionBased()) {
            if (rawOptions.size() < 2) {
                throw new BadRequestException("Question type " + type + " requires at least 2 options.");
            }
            Set<String> seen = new HashSet<>();
            for (QuestionOptionRequest option : rawOptions) {
                if (option == null || option.optionText() == null || option.optionText().isBlank()) {
                    throw new BadRequestException("Option text must not be blank.");
                }
                String text = option.optionText().trim();
                if (text.length() > MAX_OPTION_LENGTH) {
                    throw new BadRequestException("Option text must be at most " + MAX_OPTION_LENGTH + " characters.");
                }
                if (!seen.add(text.toLowerCase(Locale.ROOT))) {
                    throw new BadRequestException("Duplicate option: " + text);
                }
                normalizedOptions.add(new QuestionOptionRequest(text));
            }
            if (type == QuestionType.CHECKBOX) {
                int min = request.minSelections() != null ? request.minSelections() : (required ? 1 : 0);
                int max = request.maxSelections() != null ? request.maxSelections() : normalizedOptions.size();
                if (min < 0) {
                    throw new BadRequestException("minSelections must be zero or greater.");
                }
                if (max < 1 || max > normalizedOptions.size()) {
                    throw new BadRequestException("maxSelections must be between 1 and the number of options (" + normalizedOptions.size() + ").");
                }
                if (min > max) {
                    throw new BadRequestException("minSelections cannot be greater than maxSelections.");
                }
                if (required && min == 0) {
                    min = 1;
                }
                minSelections = min;
                maxSelections = max;
            }
            if (pattern != null) {
                throw new BadRequestException("validationPattern is only allowed for text questions.");
            }
        } else {
            if (!rawOptions.isEmpty()) {
                throw new BadRequestException("Options are only allowed for MULTIPLE_CHOICE, CHECKBOX and DROPDOWN questions.");
            }
            switch (type) {
                case SHORT_TEXT, LONG_TEXT -> {
                    int defaultMax = type == QuestionType.SHORT_TEXT ? 255 : 5000;
                    int min = request.minLength() != null ? request.minLength() : 0;
                    int max = request.maxLength() != null ? request.maxLength() : defaultMax;
                    if (min < 0) {
                        throw new BadRequestException("minLength must be zero or greater.");
                    }
                    if (max < 1 || max > MAX_TEXT_LENGTH) {
                        throw new BadRequestException("maxLength must be between 1 and " + MAX_TEXT_LENGTH + ".");
                    }
                    if (min > max) {
                        throw new BadRequestException("minLength cannot be greater than maxLength.");
                    }
                    minLength = min;
                    maxLength = max;
                    if (pattern != null) {
                        validatePattern(pattern);
                    }
                }
                case STAR_RATING -> {
                    int min = request.minValue() != null ? request.minValue() : 1;
                    int max = request.maxValue() != null ? request.maxValue() : 5;
                    if (min < 1) {
                        throw new BadRequestException("Star rating minimum value must be at least 1.");
                    }
                    if (max > 10) {
                        throw new BadRequestException("Star rating maximum value must be at most 10.");
                    }
                    if (min >= max) {
                        throw new BadRequestException("minValue must be less than maxValue.");
                    }
                    minValue = min;
                    maxValue = max;
                    pattern = null;
                }
                case NUMBER_RATING -> {
                    int min = request.minValue() != null ? request.minValue() : 0;
                    int max = request.maxValue() != null ? request.maxValue() : 10;
                    if (min >= max) {
                        throw new BadRequestException("minValue must be less than maxValue.");
                    }
                    if (max - min > MAX_RATING_SPAN) {
                        throw new BadRequestException("Numeric rating range is too large.");
                    }
                    minValue = min;
                    maxValue = max;
                    pattern = null;
                }
                default -> pattern = null;
            }
        }

        return new QuestionRequest(
                request.questionText().trim(),
                trimToNull(request.helpText()),
                type,
                required,
                request.displayOrder(),
                normalizedOptions,
                minLength,
                maxLength,
                minValue,
                maxValue,
                minSelections,
                maxSelections,
                pattern
        );
    }

    private void validatePattern(String pattern) {
        if (pattern.length() > 500) {
            throw new BadRequestException("validationPattern must be at most 500 characters.");
        }
        try {
            Pattern.compile(pattern);
        } catch (PatternSyntaxException ex) {
            throw new BadRequestException("validationPattern is not a valid regular expression.");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
