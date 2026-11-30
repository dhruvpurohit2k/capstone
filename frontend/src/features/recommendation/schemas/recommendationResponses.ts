import { z } from 'zod'
import { availablePolicySchema } from '../../policy/schemas/policyResponses.ts'
import { apiResponseSchema } from '../../../shared/schemas/apiResponse.ts'

const recommendedPolicySchema = availablePolicySchema.extend({
  recommendationId: z.number().int().positive(),
  reason: z.string().min(1),
  suitabilityDescription: z.string().min(1),
})

export const recommendationResponseSchema = apiResponseSchema(z.object({
  calculatedAge: z.number().int().nonnegative(),
  recommendations: z.array(recommendedPolicySchema),
}))

export type RecommendedPolicy = z.infer<typeof recommendedPolicySchema>
