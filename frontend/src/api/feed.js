import { request, toQuery } from './client'

export const feedApi = {
  recommendations: ({ limit } = {}) => request(`/feed/recommendations${toQuery({ limit })}`),
}
