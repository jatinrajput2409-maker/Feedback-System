-- ---------------------------------------------------------------------------
-- V3: Indexes for frequent lookups and multi-tenant filtering
-- ---------------------------------------------------------------------------

-- Colleges
CREATE INDEX idx_colleges_status ON colleges (status);
CREATE INDEX idx_colleges_deleted_at ON colleges (deleted_at);

-- Users
CREATE INDEX idx_users_college_id ON users (college_id);
CREATE INDEX idx_users_role_id ON users (role_id);
CREATE INDEX idx_users_status ON users (status);
CREATE INDEX idx_users_deleted_at ON users (deleted_at);

-- Tokens
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);
CREATE INDEX idx_revoked_tokens_expires_at ON revoked_tokens (expires_at);

-- Feedback forms
CREATE INDEX idx_feedback_forms_college_id ON feedback_forms (college_id);
CREATE INDEX idx_feedback_forms_status ON feedback_forms (status);
CREATE INDEX idx_feedback_forms_college_status ON feedback_forms (college_id, status);
CREATE INDEX idx_feedback_forms_deleted_at ON feedback_forms (deleted_at);

-- Questions and options
CREATE INDEX idx_feedback_questions_form_id ON feedback_questions (form_id);
CREATE INDEX idx_feedback_questions_form_order ON feedback_questions (form_id, display_order);
CREATE INDEX idx_feedback_options_question_id ON feedback_options (question_id);

-- Responses
CREATE INDEX idx_feedback_responses_form_id ON feedback_responses (form_id);
CREATE INDEX idx_feedback_responses_college_id ON feedback_responses (college_id);
CREATE INDEX idx_feedback_responses_college_created_at ON feedback_responses (college_id, created_at);
CREATE INDEX idx_feedback_responses_form_created_at ON feedback_responses (form_id, created_at);
CREATE INDEX idx_feedback_responses_average_rating ON feedback_responses (average_rating);

-- Answers
CREATE INDEX idx_feedback_answers_response_id ON feedback_answers (response_id);
CREATE INDEX idx_feedback_answers_question_id ON feedback_answers (question_id);

-- Activity logs
CREATE INDEX idx_activity_logs_college_id ON activity_logs (college_id);
CREATE INDEX idx_activity_logs_user_id ON activity_logs (user_id);
CREATE INDEX idx_activity_logs_action ON activity_logs (action);
CREATE INDEX idx_activity_logs_created_at ON activity_logs (created_at);
