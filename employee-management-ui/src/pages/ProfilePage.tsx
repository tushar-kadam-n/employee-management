import { useEffect, useState, type FormEvent } from 'react'
import { PageFrame } from './PageFrame'
import { Icon } from '../components/Icon'
import { useAuth } from '../contexts/AuthContext'
import { getCurrentUser, updateProfile } from '../services/auth'
import { getErrorMessage } from '../utils/errors'
import { Toast } from '../components/Toast'
import type { CurrentUser } from '../types/auth'

export function ProfilePage() {
  const { user, updateUser } = useAuth()
  const [profile, setProfile] = useState<CurrentUser | null>(user)
  const [fullName, setFullName] = useState(user?.fullName ?? '')
  const [phoneNumber, setPhoneNumber] = useState(user?.phoneNumber ?? '')
  const [address, setAddress] = useState(user?.address ?? '')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null)

  useEffect(() => {
    getCurrentUser().then(next => {
      setProfile(next); setFullName(next.fullName); setPhoneNumber(next.phoneNumber ?? ''); setAddress(next.address ?? ''); updateUser(next)
    }).catch(reason => setError(getErrorMessage(reason, 'Unable to load your profile.'))).finally(() => setLoading(false))
  }, [updateUser])

  const submit = async (event: FormEvent) => {
    event.preventDefault(); setSaving(true)
    try {
      const updated = await updateProfile({ fullName, phoneNumber: phoneNumber || null, address: address || null })
      setProfile(updated); updateUser(updated); setToast({ message: 'Profile updated.', type: 'success' })
    } catch (reason) { setToast({ message: getErrorMessage(reason, 'Unable to update your profile.'), type: 'error' }) }
    finally { setSaving(false) }
  }

  const fields: [string, string][] = [
    ['Employee ID', profile?.employeeId ? String(profile.employeeId) : 'Not linked'],
    ['Department', profile?.department ?? 'Not assigned'],
    ['Designation', profile?.designation ?? 'Not assigned'],
    ['Date of joining', profile?.dateOfJoining ?? '—'],
    ['Role', profile?.role ?? '—'],
    ['Account status', profile?.enabled ? 'Active' : 'Disabled'],
  ]

  return <PageFrame eyebrow="ACCOUNT" title="My Profile" description="Review your account and update your contact information.">
    {loading ? <section className="table-card"><div className="state-panel"><div className="spinner"/><p>Loading profile…</p></div></section> : error ? <section className="table-card"><div className="state-panel error-panel">{error}</div></section> : profile && <div className="profile-layout">
      <section className="table-card profile-card"><div className="profile-identity"><span className="profile-avatar"><Icon name="user"/></span><div><h2>{profile.fullName}</h2><p>{profile.email}</p></div><span className={`status-pill ${profile.enabled ? 'status-active' : 'status-inactive'}`}>{profile.enabled ? 'Active' : 'Disabled'}</span></div>
        <dl className="profile-details">{fields.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>
      </section>
      <section className="table-card profile-edit-card"><div className="table-card-header"><div><h2>Contact details</h2><p>Role, email, and employment status are managed by an administrator.</p></div></div>
        <form className="employee-form profile-form" onSubmit={event => void submit(event)}>
          <label>Full name<input required maxLength={150} value={fullName} onChange={event => setFullName(event.target.value)} /></label>
          <label>Email<input type="email" value={profile.email} disabled /></label>
          <label>Phone number<input maxLength={40} value={phoneNumber} onChange={event => setPhoneNumber(event.target.value)} /></label>
          <label>Address<textarea rows={3} maxLength={2000} value={address} onChange={event => setAddress(event.target.value)} /></label>
          <button className="button button-primary" disabled={saving}>{saving ? 'Saving…' : 'Save profile'}</button>
        </form>
      </section>
    </div>}
    {toast && <Toast {...toast} onClose={() => setToast(null)} />}
  </PageFrame>
}
