const ICONS = {
  SHORT_TEXT: (
    <>
      <path d="M4 7h16" />
      <path d="M4 12h10" />
      <path d="M4 17h7" />
    </>
  ),
  LONG_TEXT: (
    <>
      <path d="M4 6h16" />
      <path d="M4 10h16" />
      <path d="M4 14h12" />
      <path d="M4 18h8" />
    </>
  ),
  MULTIPLE_CHOICE: (
    <>
      <circle cx="12" cy="12" r="8" />
      <circle cx="12" cy="12" r="3" fill="currentColor" stroke="none" />
    </>
  ),
  CHECKBOX: (
    <>
      <rect x="4" y="4" width="16" height="16" rx="3" />
      <path d="M8 12l3 3 5-6" />
    </>
  ),
  DROPDOWN: (
    <>
      <rect x="3" y="6" width="18" height="12" rx="3" />
      <path d="M15 11l2 2 2-2" />
    </>
  ),
  STAR_RATING: (
    <path d="M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9 6.8 19.6l1-5.8L3.5 9.7l5.9-.9L12 3.5z" />
  ),
  NUMBER_RATING: (
    <>
      <path d="M5 9h14" />
      <path d="M5 15h14" />
      <path d="M9 5l-1 14" />
      <path d="M16 5l-1 14" />
    </>
  ),
  YES_NO: (
    <>
      <rect x="3" y="7" width="18" height="10" rx="5" />
      <circle cx="8" cy="12" r="2.5" fill="currentColor" stroke="none" />
    </>
  ),
  EMAIL: (
    <>
      <rect x="3" y="5" width="18" height="14" rx="3" />
      <path d="M4 7l8 6 8-6" />
    </>
  ),
  DATE: (
    <>
      <rect x="3" y="5" width="18" height="16" rx="3" />
      <path d="M3 10h18" />
      <path d="M8 3v4" />
      <path d="M16 3v4" />
    </>
  ),
}

export default function FieldIcon({ type, size = 18 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {ICONS[type] || ICONS.SHORT_TEXT}
    </svg>
  )
}
