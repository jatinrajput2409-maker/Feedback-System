-- ---------------------------------------------------------------------------
-- V2: Feedback forms, dynamic questions, responses, answers and activity logs
-- ---------------------------------------------------------------------------

CREATE TABLE feedback_forms (
    id UUID NOT NULL,
    college_id UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(4000),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    public_token VARCHAR(64) NOT NULL,
    allow_anonymous BOOLEAN NOT NULL DEFAULT TRUE,
    success_message VARCHAR(500),
    published_at TIMESTAMP,
    closed_at TIMESTAMP,
    deleted_at TIMESTAMP,
    created_by UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_feedback_forms PRIMARY KEY (id),
    CONSTRAINT uq_feedback_forms_public_token UNIQUE (public_token),
    CONSTRAINT fk_feedback_forms_college FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE CASCADE,
    CONSTRAINT chk_feedback_forms_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED', 'ARCHIVED'))
);

CREATE TABLE feedback_questions (
    id UUID NOT NULL,
    form_id UUID NOT NULL,
    question_text VARCHAR(2000) NOT NULL,
    help_text VARCHAR(500),
    question_type VARCHAR(30) NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INTEGER NOT NULL DEFAULT 0,
    min_length INTEGER,
    max_length INTEGER,
    min_value INTEGER,
    max_value INTEGER,
    min_selections INTEGER,
    max_selections INTEGER,
    validation_pattern VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_feedback_questions PRIMARY KEY (id),
    CONSTRAINT fk_feedback_questions_form FOREIGN KEY (form_id) REFERENCES feedback_forms (id) ON DELETE CASCADE,
    CONSTRAINT chk_feedback_questions_type CHECK (question_type IN (
        'SHORT_TEXT', 'LONG_TEXT', 'MULTIPLE_CHOICE', 'CHECKBOX', 'DROPDOWN',
        'STAR_RATING', 'NUMBER_RATING', 'YES_NO', 'EMAIL', 'DATE'
    )),
    CONSTRAINT chk_feedback_questions_order CHECK (display_order >= 0)
);

CREATE TABLE feedback_options (
    id UUID NOT NULL,
    question_id UUID NOT NULL,
    option_text VARCHAR(255) NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_feedback_options PRIMARY KEY (id),
    CONSTRAINT fk_feedback_options_question FOREIGN KEY (question_id) REFERENCES feedback_questions (id) ON DELETE CASCADE,
    CONSTRAINT chk_feedback_options_order CHECK (display_order >= 0)
);

CREATE TABLE feedback_responses (
    id UUID NOT NULL,
    form_id UUID NOT NULL,
    college_id UUID NOT NULL,
    respondent_name VARCHAR(150),
    respondent_email VARCHAR(150),
    is_anonymous BOOLEAN NOT NULL DEFAULT TRUE,
    average_rating DOUBLE PRECISION,
    ip_address VARCHAR(64),
    user_agent VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_feedback_responses PRIMARY KEY (id),
    CONSTRAINT fk_feedback_responses_form FOREIGN KEY (form_id) REFERENCES feedback_forms (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_responses_college FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE CASCADE
);

CREATE TABLE feedback_answers (
    id UUID NOT NULL,
    response_id UUID NOT NULL,
    question_id UUID NOT NULL,
    answer_text VARCHAR(10000),
    numeric_value DOUBLE PRECISION,
    rating_value DOUBLE PRECISION,
    selected_option_ids VARCHAR(2000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_feedback_answers PRIMARY KEY (id),
    CONSTRAINT uq_feedback_answers_response_question UNIQUE (response_id, question_id),
    CONSTRAINT fk_feedback_answers_response FOREIGN KEY (response_id) REFERENCES feedback_responses (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_answers_question FOREIGN KEY (question_id) REFERENCES feedback_questions (id) ON DELETE CASCADE
);

CREATE TABLE activity_logs (
    id UUID NOT NULL,
    user_id UUID,
    college_id UUID,
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60),
    entity_id UUID,
    description VARCHAR(1000),
    ip_address VARCHAR(64),
    metadata VARCHAR(2000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_activity_logs PRIMARY KEY (id)
);
