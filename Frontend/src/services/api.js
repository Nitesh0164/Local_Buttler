const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export class ApiError extends Error {
  constructor(message, status) {
    super(message)
    this.status = status // undefined when the server couldn't be reached
  }
}

/** Calls the backend and returns the response's data. Throws an ApiError with a user-friendly message. */
export async function api(path, { method = 'GET', body, token, timeout = 15000 } = {}) {
  let response
  try {
    response = await fetch(`${API_URL}${path}`, {
      method,
      headers: {
        ...(body && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
      signal: AbortSignal.timeout(timeout),
    })
  } catch (error) {
    throw new ApiError(
      error.name === 'TimeoutError'
        ? 'That took too long. Please try again.'
        : "I can't reach the server. Check that the backend is running, then try again."
    )
  }

  const result = await response.json().catch(() => null)
  if (response.ok) return result?.data

  let message = 'Something went wrong on our side. Please try again.'
  if (response.status === 429) {
    message = "You're sending messages quickly. Wait a minute, then try again."
  } else if (response.status === 400 && result?.data) {
    message = Object.values(result.data)[0]
  } else if (response.status < 500 && result?.message) {
    message = result.message
  }
  throw new ApiError(message, response.status)
}
