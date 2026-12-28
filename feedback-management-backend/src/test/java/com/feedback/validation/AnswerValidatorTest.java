package com.feedback.validation;

import com.feedback.dto.request.AnswerRequest;
import com.feedback.dto.request.FeedbackSubmissionRequest;
import com.feedback.entity.FeedbackOption;
import com.feedback.entity.FeedbackQuestion;
import com.feedback.enums.QuestionType;
import com.feedback.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnswerValidatorTest {

    private final AnswerValidator validator = new AnswerValidator();

    private FeedbackQuestion question(QuestionType type, boolean required) {
        FeedbackQuestion question = FeedbackQuestion.builder()
                .questionText("Question " + type)
                .questionType(type)
                .required(required)
                .displayOrder(0)
                .build();
        question.setId(UUID.randomUUID());
        return question;
    }

    private FeedbackOption addOption(FeedbackQuestion question, String text, int order) {
        FeedbackOption option = FeedbackOption.builder()
                .question(question)
                .optionText(text)
                .displayOrder(order)
                .build();
        option.setId(UUID.randomUUID());
        question.getOptions().add(option);
        return option;
    }

    private FeedbackSubmissionRequest submission(String name, String email, List<AnswerRequest> answers) {
        return new FeedbackSubmissionRequest(name, email, answers, null);
    }

    @Test
    void requiredAnswersAreEnforcedAndOptionalOnesMayBeSkipped() {
        FeedbackQuestion required = question(QuestionType.SHORT_TEXT, true);
        FeedbackQuestion optional = question(QuestionType.SHORT_TEXT, false);

        assertThatThrownBy(() -> validator.validate(submission(null, null, List.of()), List.of(required, optional), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("An answer is required");

        AnswerValidator.ValidationResult result = validator.validate(
                submission(null, null, List.of(new AnswerRequest(required.getId(), "  Great library  ", null, null))),
                List.of(required, optional), true);

        assertThat(result.answers()).hasSize(1);
        assertThat(result.answers().get(0).answerText()).isEqualTo("Great library");
        assertThat(result.averageRating()).isNull();
        assertThat(result.anonymous()).isTrue();
    }

    @Test
    void answersForUnknownQuestionsAndDuplicatesAreRejected() {
        FeedbackQuestion question = question(QuestionType.SHORT_TEXT, true);

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(UUID.randomUUID(), "Hello", null, null))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong to this feedback form");

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(
                        new AnswerRequest(question.getId(), "First", null, null),
                        new AnswerRequest(question.getId(), "Second", null, null))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate answer");
    }

    @Test
    void starRatingAcceptsWholeNumbersAndNormalizesToFivePointScale() {
        FeedbackQuestion rating = question(QuestionType.STAR_RATING, true);
        rating.setMinValue(1);
        rating.setMaxValue(5);

        AnswerValidator.ValidationResult fromNumber = validator.validate(
                submission(null, null, List.of(new AnswerRequest(rating.getId(), null, 4.0, null))),
                List.of(rating), true);
        assertThat(fromNumber.answers().get(0).numericValue()).isEqualTo(4.0);
        assertThat(fromNumber.answers().get(0).ratingValue()).isEqualTo(4.0);
        assertThat(fromNumber.answers().get(0).answerText()).isEqualTo("4");
        assertThat(fromNumber.averageRating()).isEqualTo(4.0);

        AnswerValidator.ValidationResult fromText = validator.validate(
                submission(null, null, List.of(new AnswerRequest(rating.getId(), "5", null, null))),
                List.of(rating), true);
        assertThat(fromText.answers().get(0).ratingValue()).isEqualTo(5.0);
        assertThat(fromText.averageRating()).isEqualTo(5.0);
    }

    @Test
    void starRatingRejectsOutOfRangeAndFractionalValues() {
        FeedbackQuestion rating = question(QuestionType.STAR_RATING, true);
        rating.setMinValue(1);
        rating.setMaxValue(5);

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(rating.getId(), null, 6.0, null))),
                List.of(rating), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("between 1 and 5");

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(rating.getId(), null, 3.5, null))),
                List.of(rating), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("whole number");
    }

    @Test
    void numberRatingNormalizesCustomRange() {
        FeedbackQuestion rating = question(QuestionType.NUMBER_RATING, true);
        rating.setMinValue(0);
        rating.setMaxValue(10);

        AnswerValidator.ValidationResult result = validator.validate(
                submission(null, null, List.of(new AnswerRequest(rating.getId(), null, 7.0, null))),
                List.of(rating), true);

        // 7 on a 0..10 range maps to 1 + (7 * 4 / 10) = 3.8 on the 1..5 scale
        assertThat(result.answers().get(0).numericValue()).isEqualTo(7.0);
        assertThat(result.answers().get(0).ratingValue()).isEqualTo(3.8);
        assertThat(result.averageRating()).isEqualTo(3.8);
    }

    @Test
    void singleChoiceAcceptsOnlyOneOwnOption() {
        FeedbackQuestion question = question(QuestionType.MULTIPLE_CHOICE, true);
        FeedbackOption library = addOption(question, "Library", 0);
        FeedbackOption labs = addOption(question, "Labs", 1);

        AnswerValidator.ValidationResult result = validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null, List.of(library.getId())))),
                List.of(question), true);
        assertThat(result.answers().get(0).answerText()).isEqualTo("Library");
        assertThat(result.answers().get(0).selectedOptionIds()).isEqualTo(library.getId().toString());

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null, List.of(UUID.randomUUID())))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong to question");

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null,
                        List.of(library.getId(), labs.getId())))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only one option");
    }

    @Test
    void checkboxEnforcesMinAndMaxSelections() {
        FeedbackQuestion question = question(QuestionType.CHECKBOX, true);
        question.setMinSelections(1);
        question.setMaxSelections(2);
        FeedbackOption a = addOption(question, "Library", 0);
        FeedbackOption b = addOption(question, "Labs", 1);
        FeedbackOption c = addOption(question, "Cafeteria", 2);

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null, List.of()))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("At least one option");

        assertThatThrownBy(() -> validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null,
                        List.of(a.getId(), b.getId(), c.getId())))),
                List.of(question), true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Select at most 2 option");

        AnswerValidator.ValidationResult result = validator.validate(
                submission(null, null, List.of(new AnswerRequest(question.getId(), null, null,
                        List.of(a.getId(), b.getId())))),
                List.of(question), true);
        assertThat(result.answers().get(0).answerText()).isEqualTo("Library, Labs");
        assertThat(result.answers().get(0).selectedOptionIds()).isEqualTo(a.getId() + "," + b.getId());
    }

    @Test
    void emailDateAndYesNoAnswersAreValidated() {
        FeedbackQuestion email = question(QuestionType.EMAIL, true);
        FeedbackQuestion date = question(QuestionType.DATE, true);
        FeedbackQuestion yesNo = question(QuestionType.YES_NO, true);
        List<FeedbackQuestion> questions = List.of(email, date, yesNo);

        List<AnswerRequest> valid = new ArrayList<>();
        valid.add(new AnswerRequest(email.getId(), "Student@Example.COM", null, null));
        valid.add(new AnswerRequest(date.getId(), "2026-12-27", null, null));
        valid.add(new AnswerRequest(yesNo.getId(), "true", null, null));

        AnswerValidator.ValidationResult result = validator.validate(submission(null, null, valid), questions, true);
        assertThat(result.answers().get(0).answerText()).isEqualTo("student@example.com");
        assertThat(result.answers().get(1).answerText()).isEqualTo("2026-12-27");
        assertThat(result.answers().get(2).answerText()).isEqualTo("Yes");

        List<AnswerRequest> invalid = new ArrayList<>();
        invalid.add(new AnswerRequest(email.getId(), "not-an-email", null, null));
        invalid.add(new AnswerRequest(date.getId(), "27-12-2026", null, null));
        invalid.add(new AnswerRequest(yesNo.getId(), "maybe", null, null));

        assertThatThrownBy(() -> validator.validate(submission(null, null, invalid), questions, true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("valid email")
                .hasMessageContaining("valid date (YYYY-MM-DD)")
                .hasMessageContaining("must be Yes or No");
    }

    @Test
    void identifiedFormsRequireNameAndEmail() {
        FeedbackQuestion question = question(QuestionType.SHORT_TEXT, false);

        assertThatThrownBy(() -> validator.validate(submission(null, null, List.of()), List.of(question), false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Respondent name is required")
                .hasMessageContaining("Respondent email is required");

        assertThatThrownBy(() -> validator.validate(submission("Asha", null, List.of()), List.of(question), false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Respondent email is required");

        AnswerValidator.ValidationResult result = validator.validate(
                submission("Asha Verma", "ASHA@Example.com", List.of()), List.of(question), false);
        assertThat(result.respondentName()).isEqualTo("Asha Verma");
        assertThat(result.respondentEmail()).isEqualTo("asha@example.com");
        assertThat(result.anonymous()).isFalse();
    }
}
