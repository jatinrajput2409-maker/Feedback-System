export const QUESTION_TYPES = [
  { value: 'SHORT_TEXT', label: 'Short text' },
  { value: 'LONG_TEXT', label: 'Long text' },
  { value: 'MULTIPLE_CHOICE', label: 'Multiple choice (one answer)' },
  { value: 'CHECKBOX', label: 'Checkboxes (multiple answers)' },
  { value: 'DROPDOWN', label: 'Dropdown' },
  { value: 'STAR_RATING', label: 'Star rating' },
  { value: 'NUMBER_RATING', label: 'Number rating' },
  { value: 'YES_NO', label: 'Yes / No' },
  { value: 'EMAIL', label: 'Email' },
  { value: 'DATE', label: 'Date' },
]

export const QUESTION_TYPE_LABELS = Object.fromEntries(QUESTION_TYPES.map((type) => [type.value, type.label]))

export const OPTION_TYPES = ['MULTIPLE_CHOICE', 'CHECKBOX', 'DROPDOWN']

export const FORM_STATUSES = ['DRAFT', 'PUBLISHED', 'CLOSED', 'ARCHIVED']

export const USER_STATUSES = ['ACTIVE', 'INACTIVE']

export const RATINGS = [1, 2, 3, 4, 5]

export const PAGE_SIZE = 10
