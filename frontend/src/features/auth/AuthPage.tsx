import { useState, type FormEvent } from 'react'
import { login } from '../../api/auth.ts'
import type { ApiFailure } from '../../api/client.ts'
import Brand from '../../shared/Brand.tsx'
import Icon from '../../shared/Icon.tsx'

type Props = {
  onLogin: (token: string) => void
}

export default function AuthPage({ onLogin }: Props) {
  const [busy, setBusy] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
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
        <Brand />
        <div className="cover-graphic" aria-hidden="true">
          <div className="cover-document cover-document-back" />
          <div className="cover-document cover-document-front">
            <span className="cover-shield"><Icon name="health_and_safety" /></span>
            <span className="cover-lines" />
          </div>
          <span className="cover-spark cover-spark-left"><Icon name="auto_awesome" /></span>
          <span className="cover-spark cover-spark-right"><Icon name="auto_awesome" /></span>
        </div>
        <div className="intro-content">
          <p className="intro-title">Your cover,<br /> in one place.</p>
        </div>
      </section>

      <section className="auth-panel" aria-labelledby="auth-title">
        <div className="auth-card">
          <h1 id="auth-title">Welcome back</h1>
          <p className="muted">Sign in to manage your insurance policies.</p>

          {errors.length > 0 && (
            <ul className="error-list" role="alert">
              {errors.map((error, index) => <li key={index}>{error.message}</li>)}
            </ul>
          )}

          <form onSubmit={submit} className="auth-form" aria-busy={busy}>
            <label>Email address
              <input name="email" type="email" autoComplete="username" maxLength={150} required />
            </label>
            <div className="password-field">
              <label htmlFor="password">Password</label>
              <div className="password-input">
                <input id="password" name="password" type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password" maxLength={72} required />
                <button className="visibility-button" type="button"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  onClick={() => setShowPassword((visible) => !visible)}>
                  <Icon name={showPassword ? 'visibility_off' : 'visibility'} />
                </button>
              </div>
            </div>
            <button className="primary-button" type="submit" disabled={busy}>
              {busy ? 'Please wait…' : 'Sign in'}
              {!busy && <Icon name="arrow_forward" />}
            </button>
          </form>
        </div>
      </section>
    </main>
  )
}
