import { useEffect, useMemo, useState } from 'react'
import './App.css'

const STORAGE_KEY = 'feedback_system_items_v1'

const INITIAL_FEEDBACK = [
  {
    id: '1',
    name: 'Aarav Sharma',
    category: 'Feature',
    rating: 5,
    message: 'Clean interface! Adding dark mode toggle would make it even better.',
    votes: 4,
    createdAt: '2026-12-26T10:30:00.000Z',
  },
  {
    id: '2',
    name: 'Priya Verma',
    category: 'UI/UX',
    rating: 4,
    message: 'Form submission is super fast and easy to use on mobile.',
    votes: 2,
    createdAt: '2026-12-27T08:15:00.000Z',
  },
]

const CATEGORIES = ['All', 'General', 'Feature', 'Bug', 'UI/UX']

function App() {
  const [items, setItems] = useState(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY)
      return saved ? JSON.parse(saved) : INITIAL_FEEDBACK
    } catch {
      return INITIAL_FEEDBACK
    }
  })

  const [name, setName] = useState('')
  const [category, setCategory] = useState('Feature')
  const [rating, setRating] = useState(5)
  const [message, setMessage] = useState('')
  const [filterCategory, setFilterCategory] = useState('All')
  const [searchQuery, setSearchQuery] = useState('')
  const [submittedNotice, setSubmittedNotice] = useState(false)

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(items))
    } catch {
      // Ignore storage quota errors
    }
  }, [items])

  const stats = useMemo(() => {
    const total = items.length
    const avg =
      total === 0
        ? '0.0'
        : (items.reduce((sum, item) => sum + item.rating, 0) / total).toFixed(1)
    return { total, avg }
  }, [items])

  const filteredItems = useMemo(() => {
    const q = searchQuery.trim().toLowerCase()
    return items.filter((item) => {
      const matchesCategory =
        filterCategory === 'All' || item.category === filterCategory
      const matchesQuery =
        !q ||
        item.name.toLowerCase().includes(q) ||
        item.message.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q)
      return matchesCategory && matchesQuery
    })
  }, [items, filterCategory, searchQuery])

  const handleSubmit = (e) => {
    e.preventDefault()
    if (!name.trim() || !message.trim()) return

    const newItem = {
      id: Date.now().toString(),
      name: name.trim(),
      category,
      rating,
      message: message.trim(),
      votes: 0,
      createdAt: new Date().toISOString(),
    }

    setItems((prev) => [newItem, ...prev])
    setName('')
    setMessage('')
    setRating(5)
    setSubmittedNotice(true)
    setTimeout(() => setSubmittedNotice(false), 2500)
  }

  const handleVote = (id) => {
    setItems((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, votes: item.votes + 1 } : item,
      ),
    )
  }

  const handleDelete = (id) => {
    setItems((prev) => prev.filter((item) => item.id !== id))
  }

  return (
    <div className="app-shell">
      <header className="app-header">
        <div>
          <span className="badge">Feedback System</span>
          <h1>Share Your Feedback</h1>
          <p className="subtitle">
            Help us improve by submitting bug reports, feature ideas, or general thoughts.
          </p>
        </div>
        <div className="stats-row">
          <div className="stat-card">
            <span className="stat-value">{stats.total}</span>
            <span className="stat-label">Total Feedback</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{stats.avg} ★</span>
            <span className="stat-label">Avg Rating</span>
          </div>
        </div>
      </header>

      <main className="main-grid">
        <section className="card form-card">
          <h2>Submit Feedback</h2>
          <form onSubmit={handleSubmit} className="feedback-form">
            <label>
              <span>Your Name</span>
              <input
                type="text"
                placeholder="e.g. Jatin Rajput"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
              />
            </label>

            <div className="form-row">
              <label>
                <span>Category</span>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                >
                  {CATEGORIES.filter((c) => c !== 'All').map((cat) => (
                    <option key={cat} value={cat}>
                      {cat}
                    </option>
                  ))}
                </select>
              </label>

              <label>
                <span>Rating</span>
                <div className="star-picker" role="group" aria-label="Rating">
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button
                      key={star}
                      type="button"
                      className={`star-btn ${star <= rating ? 'active' : ''}`}
                      onClick={() => setRating(star)}
                      aria-label={`${star} star`}
                    >
                      ★
                    </button>
                  ))}
                </div>
              </label>
            </div>

            <label>
              <span>Message</span>
              <textarea
                rows="4"
                placeholder="Write your feedback here..."
                value={message}
                onChange={(e) => setMessage(e.target.value)}
                required
              />
            </label>

            <button type="submit" className="submit-btn">
              Submit Feedback
            </button>

            {submittedNotice && (
              <p className="success-toast">Thanks! Your feedback has been added.</p>
            )}
          </form>
        </section>

        <section className="card list-card">
          <div className="list-header">
            <h2>Recent Feedback</h2>
            <input
              type="search"
              className="search-input"
              placeholder="Search feedback..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>

          <div className="filter-pills">
            {CATEGORIES.map((cat) => (
              <button
                key={cat}
                type="button"
                className={`pill ${filterCategory === cat ? 'active' : ''}`}
                onClick={() => setFilterCategory(cat)}
              >
                {cat}
              </button>
            ))}
          </div>

          {filteredItems.length === 0 ? (
            <div className="empty-state">
              No feedback matches your filter yet.
            </div>
          ) : (
            <ul className="feedback-list">
              {filteredItems.map((item) => (
                <li key={item.id} className="feedback-item">
                  <div className="item-top">
                    <div>
                      <strong>{item.name}</strong>
                      <span className="category-tag">{item.category}</span>
                    </div>
                    <span className="item-rating">
                      {'★'.repeat(item.rating)}
                      {'☆'.repeat(5 - item.rating)}
                    </span>
                  </div>
                  <p className="item-message">{item.message}</p>
                  <div className="item-actions">
                    <button
                      type="button"
                      className="action-btn"
                      onClick={() => handleVote(item.id)}
                    >
                      ▲ Helpful ({item.votes})
                    </button>
                    <button
                      type="button"
                      className="action-btn delete-btn"
                      onClick={() => handleDelete(item.id)}
                    >
                      Delete
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      </main>
    </div>
  )
}

export default App
