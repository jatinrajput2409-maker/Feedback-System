package com.feedback.validation;

import com.feedback.dto.request.QuestionOptionRequest;
import com.feedback.dto.request.QuestionRequest;
import com.feedback.enums.QuestionType;
import com.feedback.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionValidatorTest {

    private final QuestionValidator validator = new QuestionValidator();

    private QuestionRequest optionRequest(QuestionType type,
                                          List<QuestionOptionRequest> options,
                                          Boolean required,
                                          Integer minSelections,
                                          Integer maxSelections) {
        return new QuestionRequest("Pick one", "  help  ", type, required, null, options,
                null, null, null, null, minSelections, maxSelections, null);
    }

    private QuestionRequest textRequest(QuestionType type, Integer minLength, Integer maxLength, String pattern) {
        return new QuestionRequest("Tell us more", "  help  ", type, true, null, null,
                minLength, maxLength, null, null, null, null, pattern);
    }

    @Test
    void starRatingAppliesDefaultRangeAndRequired() {
        QuestionRequest request = new QuestionRequest("Rate us", null, QuestionType.STAR_RATING, null, null,
                null, null, null, null, null, null, null, null);

        QuestionRequest normalized = validator.validateAndNormalize(request);

        assertThat(normalized.required()).isTrue();
        assertThat(normalized.minValue()).isEqualTo(1);
        assertThat(normalized.maxValue()).isEqualTo(5);
        assertThat(normalized.options()).isEmpty();
        assertThat(normalized.questionText()).isEqualTo("Rate us");
    }

    @Test
    void starRatingRejectsInvalidRange() {
        QuestionRequest request = new QuestionRequest("Rate us", null, QuestionType.STAR_RATING, true, null,
                null, null, null, 5, 5, null, null, null);

        assertThatThrownBy(() -> validator.validateAndNormalize(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minValue must be less than maxValue");
    }

    @Test
    void numberRatingDefaultsToZeroToTen() {
        QuestionRequest request = new QuestionRequest("Score", null, QuestionType.NUMBER_RATING, true, null,
                null, null, null, null, null, null, null, null);

        QuestionRequest normalized = validator.validateAndNormalize(request);

        assertThat(normalized.minValue()).isEqualTo(0);
        assertThat(normalized.maxValue()).isEqualTo(10);
    }

    @Test
    void optionQuestionRequiresAtLeastTwoOptions() {
        QuestionRequest request = optionRequest(QuestionType.MULTIPLE_CHOICE,
                List.of(new QuestionOptionRequest("Only one")), true, null, null);

        assertThatThrownBy(() -> validator.validateAndNormalize(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("requires at least 2 options");
    }

    @Test
    void optionQuestionRejectsDuplicateOptions() {
        QuestionRequest request = optionRequest(QuestionType.DROPDOWN,
                List.of(new QuestionOptionRequest("Library"), new QuestionOptionRequest("library")), true, null, null);

        assertThatThrownBy(() -> validator.validateAndNormalize(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate option");
    }

    @Test
    void checkboxAppliesSelectionLimitsFromDefaults() {
        List<QuestionOptionRequest> options = List.of(
                new QuestionOptionRequest("Library"), new QuestionOptionRequest("Labs"), new QuestionOptionRequest("Cafe"));

        QuestionRequest required = validator.validateAndNormalize(
                optionRequest(QuestionType.CHECKBOX, options, true, null, null));
        assertThat(required.minSelections()).isEqualTo(1);
        assertThat(required.maxSelections()).isEqualTo(3);
        assertThat(required.required()).isTrue();

        QuestionRequest optional = validator.validateAndNormalize(
                optionRequest(QuestionType.CHECKBOX, options, false, null, null));
        assertThat(optional.minSelections()).isEqualTo(0);
        assertThat(optional.maxSelections()).isEqualTo(3);
        assertThat(optional.required()).isFalse();
    }

    @Test
    void checkboxRejectsLimitsOutsideOptionCount() {
        List<QuestionOptionRequest> options = List.of(new QuestionOptionRequest("A"), new QuestionOptionRequest("B"));

        assertThatThrownBy(() -> validator.validateAndNormalize(
                optionRequest(QuestionType.CHECKBOX, options, true, null, 5)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("maxSelections must be between 1 and the number of options");

        assertThatThrownBy(() -> validator.validateAndNormalize(
                optionRequest(QuestionType.CHECKBOX, options, true, 2, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minSelections cannot be greater than maxSelections");
    }

    @Test
    void optionQuestionRejectsValidationPattern() {
        QuestionRequest request = optionRequest(QuestionType.MULTIPLE_CHOICE,
                List.of(new QuestionOptionRequest("A"), new QuestionOptionRequest("B")), true, null, null);
        QuestionRequest withPattern = new QuestionRequest(request.questionText(), null, request.questionType(),
                true, null, request.options(), null, null, null, null, null, null, "^A$");

        assertThatThrownBy(() -> validator.validateAndNormalize(withPattern))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("validationPattern is only allowed for text questions");
    }

    @Test
    void textQuestionAppliesDefaultLengthLimitsAndTrimsHelpText() {
        QuestionRequest normalized = validator.validateAndNormalize(
                textRequest(QuestionType.SHORT_TEXT, null, null, null));

        assertThat(normalized.minLength()).isEqualTo(0);
        assertThat(normalized.maxLength()).isEqualTo(255);
        assertThat(normalized.helpText()).isEqualTo("help");

        QuestionRequest longText = validator.validateAndNormalize(
                textRequest(QuestionType.LONG_TEXT, null, null, null));
        assertThat(longText.maxLength()).isEqualTo(5000);
    }

    @Test
    void textQuestionRejectsInvalidLimitsAndRegex() {
        assertThatThrownBy(() -> validator.validateAndNormalize(textRequest(QuestionType.SHORT_TEXT, 10, 5, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minLength cannot be greater than maxLength");

        assertThatThrownBy(() -> validator.validateAndNormalize(textRequest(QuestionType.SHORT_TEXT, null, null, "[")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not a valid regular expression");
    }

    @Test
    void nonOptionQuestionRejectsOptions() {
        QuestionRequest request = new QuestionRequest("Yes or no?", null, QuestionType.YES_NO, true, null,
                List.of(new QuestionOptionRequest("Yes"), new QuestionOptionRequest("No")), null, null, null, null, null, null, null);

        assertThatThrownBy(() -> validator.validateAndNormalize(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Options are only allowed");
    }
}
