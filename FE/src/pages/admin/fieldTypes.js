export const FIELD_TYPES = [
  'SHORT_TEXT',
  'LONG_TEXT',
  'MULTIPLE_CHOICE',
  'CHECKBOX',
  'DROPDOWN',
  'STAR_RATING',
  'NUMBER_RATING',
  'YES_NO',
  'EMAIL',
  'DATE',
]

export const FIELD_META = {
  SHORT_TEXT: { label: 'Short text', desc: 'Single-line answer' },
  LONG_TEXT: { label: 'Long text', desc: 'Multi-line paragraph' },
  MULTIPLE_CHOICE: { label: 'Multiple choice', desc: 'Pick one option' },
  CHECKBOX: { label: 'Checkboxes', desc: 'Pick many options' },
  DROPDOWN: { label: 'Dropdown', desc: 'Select from a list' },
  STAR_RATING: { label: 'Star rating', desc: 'Rate with stars' },
  NUMBER_RATING: { label: 'Number rating', desc: 'Score on a scale' },
  YES_NO: { label: 'Yes / No', desc: 'Simple binary answer' },
  EMAIL: { label: 'Email', desc: 'Valid email address' },
  DATE: { label: 'Date', desc: 'Pick a date' },
}
