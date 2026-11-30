import { formatCurrency, formatLabel, formatPolicyTerm } from './formatPolicy.ts'
import Icon from '../../shared/Icon.tsx'
import type { AvailablePolicy } from './schemas/policyResponses.ts'

type Props<T extends AvailablePolicy> = {
  caption: string
  policies: T[]
  onRegister: (policy: T) => void
  recommendation?: (policy: T) => { reason: string; suitabilityDescription: string }
}

export default function AvailablePolicyTable<T extends AvailablePolicy>({
  caption, policies, onRegister, recommendation,
}: Props<T>) {
  return (
    <div className="policy-table" tabIndex={0} role="region" aria-label={caption}>
      <table role="table">
        <caption>{caption}</caption>
        <thead role="rowgroup">
          <tr role="row">
            <th scope="col">Policy</th>
            <th scope="col">Term</th>
            <th scope="col">Sum insured</th>
            <th scope="col">Premium</th>
            {recommendation && (
              <>
                <th scope="col">Recommendation reason</th>
                <th scope="col">Suitability</th>
              </>
            )}
            <th scope="col">Action</th>
          </tr>
        </thead>
        <tbody role="rowgroup">
          {policies.map((policy) => {
            const fit = recommendation?.(policy)
            return (
              <tr key={policy.productId} role="row">
                <th className="policy-identity" scope="row" role="rowheader">
                  <div className="policy-name">
                    <span className="policy-symbol"><Icon name="description" /></span>
                    <div>{policy.policyName}
                      <span className="policy-secondary">{policy.productCode} · {formatLabel(policy.policyType)}</span>
                    </div>
                  </div>
                </th>
                <td className="policy-term" data-label="Term" role="cell">{formatPolicyTerm(policy.termYears)}</td>
                <td className="policy-money" data-label="Sum insured" role="cell">{formatCurrency(policy.sumInsured)}</td>
                <td className="policy-money" data-label="Premium" role="cell">
                  {formatCurrency(policy.premiumAmount)}
                  <span className="policy-secondary">{formatLabel(policy.premiumFrequency)}</span>
                </td>
                {fit && (
                  <>
                    <td className="policy-recommendation-reason" data-label="Recommendation reason" role="cell">{fit.reason}</td>
                    <td className="policy-recommendation-reason" data-label="Suitability" role="cell">{fit.suitabilityDescription}</td>
                  </>
                )}
                <td className="policy-action" role="cell">
                  <button className="secondary-button" type="button"
                    aria-label={`Register for ${policy.policyName}`} onClick={() => onRegister(policy)}>
                    Register <Icon name="arrow_forward" />
                  </button>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
