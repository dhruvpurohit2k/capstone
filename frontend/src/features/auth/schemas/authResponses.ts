import { z } from 'zod'
import { apiResponseSchema } from '../../../shared/schemas/apiResponse.ts'

export const loginResponseSchema = apiResponseSchema(z.object({
  token: z.string().min(1),
  tokenType: z.literal('Bearer'),
}))

export const csrfResponseSchema = apiResponseSchema(z.object({
  token: z.string().min(1),
  headerName: z.literal('X-XSRF-TOKEN'),
}))

export const logoutResponseSchema = apiResponseSchema(z.object({
  message: z.string().min(1),
}))
