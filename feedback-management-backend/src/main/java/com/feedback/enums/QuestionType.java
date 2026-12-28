package com.feedback.enums;

public enum QuestionType {
    SHORT_TEXT,
    LONG_TEXT,
    MULTIPLE_CHOICE,
    CHECKBOX,
    DROPDOWN,
    STAR_RATING,
    NUMBER_RATING,
    YES_NO,
    EMAIL,
    DATE;

    public boolean isOptionBased() {
        return this == MULTIPLE_CHOICE || this == CHECKBOX || this == DROPDOWN;
    }

    public boolean isRating() {
        return this == STAR_RATING || this == NUMBER_RATING;
    }

    public boolean isTextBased() {
        return this == SHORT_TEXT || this == LONG_TEXT || this == EMAIL || this == DATE;
    }
}
