import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { api } from '../services/api'

const SIGNED_OUT = { user: null, accessToken: null, refreshToken: null, isAuthenticated: false }

const toSession = ({ user, accessToken, refreshToken }) => ({
  user: { id: user.id, name: user.name, email: user.email, role: user.role },
  accessToken,
  refreshToken,
  isAuthenticated: true,
})

function expiresSoon(token) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return payload.exp * 1000 < Date.now() + 30000
  } catch {
    return true
  }
}

let refreshing = null

export const useAuthStore = create(
  persist(
    (set, get) => {
      const authenticate = async (path, body) => {
        try {
          const data = await api(path, { method: 'POST', body })
          set(toSession(data))
          return { success: true, user: get().user }
        } catch (error) {
          return { success: false, message: error.message }
        }
      }

      return {
        ...SIGNED_OUT,

        signup: ({ name, email, password }) =>
          authenticate('/api/auth/signup', { name: name.trim(), email: email.trim(), password }),

        login: ({ email, password }) => authenticate('/api/auth/login', { email: email.trim(), password }),

        logout: () => {
          const { refreshToken } = get()
          set(SIGNED_OUT)
          // Signing out here always works; telling the server is best effort
          if (refreshToken) {
            api('/api/auth/logout', { method: 'POST', body: { refreshToken } }).catch(() => {})
          }
        },

        /**
         * A valid access token, renewed first if it's about to expire. Null when signed out.
         * Signs the user out if the session can't be renewed.
         */
        getToken: async () => {
          const { accessToken, refreshToken } = get()
          if (!refreshToken) return null
          if (!expiresSoon(accessToken)) return accessToken

          // Refresh tokens are single use, so simultaneous callers must share one request
          refreshing ??= api('/api/auth/refresh', { method: 'POST', body: { refreshToken } }).finally(() => {
            refreshing = null
          })
          try {
            const data = await refreshing
            if (get().refreshToken === refreshToken) set(toSession(data))
            return data.accessToken
          } catch (error) {
            if (error.status === 401 && get().refreshToken === refreshToken) set(SIGNED_OUT)
            throw error
          }
        },
      }
    },
    {
      name: 'complete-jaipur-auth',
      version: 2,
      // Version 0 kept plain-text passwords in the browser, and version 1 allowed a demo admin
      // with no backend account. Keep only real sessions.
      migrate: (state, version) => (version >= 1 && state.refreshToken ? state : SIGNED_OUT),
      partialize: ({ user, accessToken, refreshToken, isAuthenticated }) => ({
        user, accessToken, refreshToken, isAuthenticated,
      }),
    }
  )
)
