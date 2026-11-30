import { useState, type FormEvent } from 'react'
import { login } from '../../api/auth.ts'
import type { ApiFailure } from '../../api/client.ts'

type Props = {
  onLogin: (token: string) => void
}

export default function AuthPage({ onLogin }: Props) {
  const [busy, setBusy] = useState(false)
  const [errors, setErrors] = useState<ApiFailure['errors']>([])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setBusy(true)
    setErrors([])

    try {
      const result = await login({ email: String(form.get('email')), password: String(form.get('password')) })
      if (result.success) {
        onLogin(result.data.token)
      } else {
        setErrors(result.errors)
      }
    } catch {
      setErrors([{ fieldName: null, message: 'Could not reach HealthDekho. Please try again.' }])
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="auth-layout">
      <section className="auth-intro" aria-label="HealthDekho">
        <div className="brand"><span className="brand-mark" aria-hidden="true">+</span> HealthDekho</div>
        <div className="intro-content">
          <h1>Your cover,<br /> in one place.</h1>
          <p>Manage your insurance policies and find cover that fits your needs.</p>
        </div>
      </section>

      <section className="auth-panel" aria-labelledby="auth-title">
        <div className="auth-card">
          <h2 id="auth-title">Welcome back</h2>
          <p className="muted">Sign in to manage your policies.</p>

          {errors.length > 0 && (
            <ul className="error-list" role="alert">
              {errors.map((error, index) => <li key={index}>{error.message}</li>)}
            </ul>
          )}

          <form onSubmit={submit} className="auth-form">
            <label>Email address
              <input name="email" type="email" autoComplete="username" maxLength={150} required />
            </label>
            <label>Password
              <input name="password" type="password" autoComplete="current-password" maxLength={72} required />
            </label>
            <button className="primary-button" type="submit" disabled={busy}>
              {busy ? 'Please wait…' : 'Sign in'}
            </button>
          </form>
        </div>
      </section>
    </main>
  )
}
