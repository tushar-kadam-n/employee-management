import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'

export type ThemePreference = 'light' | 'dark' | 'midnight' | 'forest' | 'system'
interface ThemeContextValue { theme: ThemePreference; setTheme: (theme: ThemePreference) => void }
const ThemeContext = createContext<ThemeContextValue | null>(null)
const storageKey = 'ems-theme'

function storedTheme(): ThemePreference {
  try {
    const value = localStorage.getItem(storageKey)
    if (value === 'light' || value === 'dark' || value === 'midnight' || value === 'forest' || value === 'system') return value
  } catch { /* Storage can be unavailable in restricted browser contexts. */ }
  return 'system'
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [theme, setTheme] = useState<ThemePreference>(storedTheme)

  useEffect(() => {
    document.documentElement.dataset.theme = theme
    try { localStorage.setItem(storageKey, theme) } catch { /* Theme still applies for this session. */ }
  }, [theme])

  const value = useMemo(() => ({ theme, setTheme }), [theme])
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useTheme() {
  const context = useContext(ThemeContext)
  if (!context) throw new Error('useTheme must be used inside ThemeProvider')
  return context
}
