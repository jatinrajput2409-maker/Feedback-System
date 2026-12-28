package com.feedback.service;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportService {

    GeneratedReport generateFormReport(UUID formId);

    GeneratedReport generateResponsesReport(UUID formId, LocalDate from, LocalDate to);
}
