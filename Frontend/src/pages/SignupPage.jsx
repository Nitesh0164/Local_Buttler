import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import AuthLayout from '../components/layout/AuthLayout'
import { useAuthStore } from '../store/useAuthStore'

export default function SignupPage() {
  const navigate = useNavigate()
  const { signup } = useAuthStore()

  const [form, setForm] = useState({
    name: '',
    email: '',
    password: '',
    confirmPassword: '',
  })

  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const handleChange = (field, value) => {
    setForm((prev) => ({
      ...prev,
      [field]: value,
    }))
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')

    if (!form.name.trim() || !form.email.trim() || !form.password.trim()) {
      setError('Please fill all required fields')
      return
    }

    if (form.password.length < 6) {
      setError('Password must be at least 6 characters')
      return
    }

    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match')
      return
    }

    setLoading(true)

    await new Promise((r) => setTimeout(r, 500))

    const result = signup({
      name: form.name,
      email: form.email,
      password: form.password,
    })

    setLoading(false)

    if (!result.success) {
      setError(result.message || 'Signup failed')
      return
    }

    if (result.user.role === 'ADMIN') {
      navigate('/admin', { replace: true })
      return
    }

    navigate('/', { replace: true })
  }

  return (
    <AuthLayout signup>
          <div className="mb-8">
            <p className="eyebrow">A NEW ADVENTURE</p>
            <h1 className="font-display font-semibold text-ink mb-3">
              Make yourself at home.
            </h1>
            <p className="text-sm text-ink-muted">
              Save your trips and personalise your Jaipur planning experience.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="name" className="block text-xs font-semibold text-ink mb-1.5">Full Name</label>
              <input
                type="text"
                className="input"
                id="name" autoComplete="name" required value={form.name}
                onChange={(e) => handleChange('name', e.target.value)}
                placeholder="Your full name"
              />
            </div>

            <div>
              <label htmlFor="email" className="block text-xs font-semibold text-ink mb-1.5">Email</label>
              <input
                type="email"
                className="input"
                id="email" autoComplete="email" required value={form.email}
                onChange={(e) => handleChange('email', e.target.value)}
                placeholder="you@example.com"
              />
            </div>

            <div>
              <label htmlFor="password" className="block text-xs font-semibold text-ink mb-1.5">Password</label>
              <input
                type="password"
                className="input"
                id="password" autoComplete="new-password" required value={form.password}
                onChange={(e) => handleChange('password', e.target.value)}
                placeholder="Minimum 6 characters"
              />
            </div>

            <div>
              <label htmlFor="confirmPassword" className="block text-xs font-semibold text-ink mb-1.5">Confirm Password</label>
              <input
                type="password"
                className="input"
                id="confirmPassword" autoComplete="new-password" required value={form.confirmPassword}
                onChange={(e) => handleChange('confirmPassword', e.target.value)}
                placeholder="Re-enter password"
              />
            </div>

            {error ? (
              <div className="rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-600" role="alert">
                {error}
              </div>
            ) : null}

            <button
              type="submit"
              disabled={loading}
              className="btn-primary w-full justify-center py-3"
            >
              {loading ? 'Creating account...' : 'Sign Up'}
            </button>
          </form>

          <div className="mt-5 text-sm text-ink-muted text-center">
            Already have an account?{' '}
            <Link to="/login" className="text-primary font-semibold hover:underline">
              Login
            </Link>
          </div>
    </AuthLayout>
  )
}
