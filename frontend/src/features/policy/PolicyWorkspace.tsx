import { useEffect, useState } from 'react'
import { logout } from '../../api/auth.ts'
import { browsePolicies, getDueSum, getSubscribedPolicies, getUpcomingInstallments } from '../../api/policy.ts'
import Brand from '../../shared/Brand.tsx'
import Icon from '../../shared/Icon.tsx'
import RecommendationPage from '../recommendation/RecommendationPage.tsx'
import { formatCurrency, formatDate, formatLabel, formatPolicyTerm } from './formatPolicy.ts'
import AvailablePolicyTable from './AvailablePolicyTable.tsx'
import PolicyRegistrationPage from './PolicyRegistrationPage.tsx'
import type { AvailablePolicy, SubscribedPolicy } from './schemas/policyResponses.ts'

const sections = ['Dashboard', 'Browse Policy', 'AI Recommendations'] as const
type Section = typeof sections[number]
const sectionDetails: Record<Section, { icon: string; shortLabel: string }> = {
  Dashboard: { icon: 'dashboard', shortLabel: 'Dashboard' },
  'Browse Policy': { icon: 'grid_view', shortLabel: 'Browse' },
  'AI Recommendations': { icon: 'auto_awesome', shortLabel: 'AI matches' },
}


type Props = {
  token: string
  onSignOut: () => void
}

export default function PolicyWorkspace({ token, onSignOut }: Props) {
  const [section, setSection] = useState<Section>('Dashboard')
  const [selection, setSelection] = useState<number | null>(null)
  const [registeredProducts, setRegisteredProducts] = useState<number[]>([])
  const [signingOut, setSigningOut] = useState(false)
  const [signOutError, setSignOutError] = useState('')

  async function signOut() {
    setSigningOut(true)
    setSignOutError('')
    try {
      const response = await logout()
      if (response.success) onSignOut()
      else setSignOutError(response.errors[0]?.message || 'Could not sign out. Please try again.')
    } catch {
      setSignOutError('Could not sign out. Please try again.')
    } finally {
      setSigningOut(false)
    }
  }

  function selectSection(item: Section) {
    setSelection(null)
    setSection(item)
  }

  return (
    <div className="workspace">
      <a className="skip-link" href="#workspace-content">Skip to content</a>
      <aside className="sidebar">
        <Brand />
        <nav aria-label="Main navigation">
          {sections.map((item) => (
            <button key={item} type="button" aria-current={item === section ? 'page' : undefined}
              onClick={() => selectSection(item)}>
              <Icon name={sectionDetails[item].icon} />
              <span className="nav-label">{item}</span>
              <span className="nav-short-label">{sectionDetails[item].shortLabel}</span>
            </button>
          ))}
        </nav>
        <button className="signout" type="button" onClick={signOut} disabled={signingOut}>
          <Icon name="logout" />
          {signingOut ? 'Signing out…' : 'Sign out'}
        </button>
      </aside>

      <main id="workspace-content" className="workspace-content" tabIndex={-1}>
        <div className="workspace-inner">
          {signOutError && <p className="error-list" role="alert">{signOutError}</p>}
          {selection !== null ? (
            <PolicyRegistrationPage key={selection} productId={selection} token={token} onSignOut={onSignOut}
              backLabel={`Back to ${section}`}
              onBack={() => setSelection(null)} onDashboard={() => selectSection('Dashboard')}
              onRegistered={(productId) => setRegisteredProducts((products) => [...products, productId])} />
          ) : (
            <>
              <header className="workspace-heading">
                <h1>{section}</h1>
                {section === 'Dashboard' && (
                  <button className="secondary-button" type="button" onClick={() => selectSection('Browse Policy')}>
                    Browse policies <Icon name="arrow_forward" />
                  </button>
                )}
              </header>
              {section === 'Dashboard' && (
                <>
                  <section className="dashboard-feature" aria-labelledby="dashboard-feature-title">
                    <Icon name="auto_awesome" />
                    <h2 id="dashboard-feature-title">Find cover that fits.</h2>
                    <p>Explore eligible policies based on your insurance goals.</p>
                    <button className="feature-button" type="button" onClick={() => selectSection('AI Recommendations')}>
                      Explore AI recommendations <Icon name="arrow_forward" />
                    </button>
                  </section>
                  <PaymentSummary token={token} onSignOut={onSignOut} />
                </>
              )}
              {section !== 'AI Recommendations' && (
                <PolicyList key={section} token={token} onSignOut={onSignOut} browse={section === 'Browse Policy'}
                  onRegister={setSelection} />
              )}
            </>
          )}
          {section === 'AI Recommendations' && (
            <div hidden={selection !== null}>
              <RecommendationPage token={token} onSignOut={onSignOut} registeredProducts={registeredProducts}
                onRegister={setSelection} />
            </div>
          )}
        </div>
      </main>
    </div>
  )
}

type PaymentCardContent = { value: string; detail: string } | { error: string } | null

function PaymentSummary({ token, onSignOut }: Props) {
  const [total, setTotal] = useState<PaymentCardContent>(null)
  const [upcoming, setUpcoming] = useState<PaymentCardContent>(null)

  useEffect(() => {
    let active = true

    getDueSum(token).then((response) => {
      if (!active) return
      if (response.success) {
        setTotal({ value: formatCurrency(response.data.totalAmountDue), detail: 'Unpaid amounts due today or earlier, including penalties' })
      } else if (response.status === 401) {
        onSignOut()
      } else {
        setTotal({ error: 'Could not load the total due.' })
      }
    }).catch(() => {
      if (active) setTotal({ error: 'Could not load the total due.' })
    })

    getUpcomingInstallments(token).then((response) => {
      if (!active) return
      if (!response.success) {
        if (response.status === 401) onSignOut()
        else setUpcoming({ error: 'Could not load upcoming payments.' })
        return
      }

      const [next] = response.data
      if (!next) {
        setUpcoming({ value: 'None scheduled', detail: 'You have no upcoming installments.' })
        return
      }

      const count = response.data.length
      const nextAmount = response.data.reduce((sum, installment) => sum + installment.amountDue, 0)
      const dueDate = formatDate(next.dueDate)
      setUpcoming({
        value: formatCurrency(nextAmount),
        detail: `Due ${dueDate} · ${count} ${count === 1 ? 'installment' : 'installments'}`,
      })
    }).catch(() => {
      if (active) setUpcoming({ error: 'Could not load upcoming payments.' })
    })

    return () => { active = false }
  }, [token, onSignOut])

  return (
    <section className="payment-summary" aria-label="Payment summary">
      <PaymentCard title="Total due" content={total} icon="account_balance_wallet" />
      <PaymentCard title="Upcoming payment" content={upcoming} icon="calendar_month" />
    </section>
  )
}

function PaymentCard({ title, content, icon }: {
  title: string
  content: PaymentCardContent
  icon: string
}) {
  return (
    <article className="payment-card">
      <h2><span className="metric-icon"><Icon name={icon} /></span>{title}</h2>
      <div aria-live="polite">
        {!content ? <p className="payment-card-detail">Loading…</p> : 'error' in content ? (
          <p className="payment-card-detail">{content.error}</p>
        ) : (
          <>
            <p className="payment-card-value">{content.value}</p>
            <p className="payment-card-detail">{content.detail}</p>
          </>
        )}
      </div>
    </article>
  )
}

function PolicyList({ token, onSignOut, browse, onRegister }: Props & {
  browse: boolean
  onRegister: (productId: number) => void
}) {
  const [rows, setRows] = useState<(AvailablePolicy | SubscribedPolicy)[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    const request = browse ? browsePolicies(token) : getSubscribedPolicies(token)

    request.then((response) => {
      if (!active) return
      if (response.success) {
        setRows(response.data)
      } else if (response.status === 401) {
        onSignOut()
      } else {
        setError(response.errors[0]?.message || 'Could not load policies.')
      }
    }).catch(() => {
      if (active) setError('Could not load policies. Please try again.')
    })

    return () => { active = false }
  }, [token, browse, onSignOut])

  if (error) return <p className="error-list" role="alert">{error}</p>
  if (!rows) return <p role="status" className="empty-state">Loading policies…</p>
  if (rows.length === 0) {
    return <p className="empty-state">{browse ? 'No policies are currently available.' : 'You haven’t registered for a policy yet.'}</p>
  }

  if (!browse) return <SubscribedPolicyTable policies={rows.filter((policy) => 'policyId' in policy)} />

  return (
    <AvailablePolicyTable caption="Available policies" policies={rows.filter((policy) => 'productId' in policy)}
      onRegister={(policy) => onRegister(policy.productId)} />
  )
}

function SubscribedPolicyTable({ policies }: { policies: SubscribedPolicy[] }) {
  return (
    <div className="policy-table" tabIndex={0} role="region" aria-label="Your policies">
      <table role="table">
        <caption>Your policies</caption>
        <thead role="rowgroup">
          <tr role="row">
            <th scope="col">Policy</th>
            <th scope="col">Term</th>
            <th scope="col">Coverage period</th>
            <th scope="col">Premium</th>
            <th scope="col">Sum insured</th>
            <th scope="col">Status</th>
          </tr>
        </thead>
        <tbody role="rowgroup">
          {policies.map((policy) => (
            <tr key={policy.policyId} role="row">
              <th className="policy-identity" scope="row" role="rowheader">
                <div className="policy-name">
                  <span className="policy-symbol"><Icon name="description" /></span>
                  <div>{policy.policyName}
                    <span className="policy-secondary">{policy.policyNumber} · {formatLabel(policy.policyType)}</span>
                  </div>
                </div>
              </th>
              <td className="policy-term" data-label="Term" role="cell">{formatPolicyTerm(policy.termYears)}</td>
              <td data-label="Coverage period" role="cell">
                {formatDate(policy.startDate)}
                <span className="policy-secondary">to {formatDate(policy.maturityDate)}</span>
              </td>
              <td className="policy-money" data-label="Premium" role="cell">
                {formatCurrency(policy.premiumAmount)}
                <span className="policy-secondary">{formatLabel(policy.premiumFrequency)}</span>
              </td>
              <td className="policy-money" data-label="Sum insured" role="cell">{formatCurrency(policy.sumInsured)}</td>
              <td data-label="Status" role="cell">
                <span className="policy-status" data-status={policy.status ?? undefined}>
                  {policy.status ? formatLabel(policy.status) : 'Unknown'}
                </span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
