import { useCallback, useEffect, useState } from 'react'
import './App.css'

const API = import.meta.env.VITE_API_BASE || ''
const ITEM_CATEGORIES = ['ELECTRONICS', 'WALLET', 'ID_CARD', 'CERTIFICATE', 'KEYS', 'BOTTLE', 'BAG', 'BOOKS', 'OTHER']
const isIdBased = (category) => category === 'ID_CARD' || category === 'CERTIFICATE'
const displayLabel = (value) => value
  ? value.toLowerCase().replace(/_/g, ' ').replace(/^\w/, (letter) => letter.toUpperCase())
  : 'Not provided'

function rejectNonNumericOtp(event) {
  if (/\D/.test(event.currentTarget.value)) event.currentTarget.value = ''
}

function prepareOtpInput(event) {
  const input = event.currentTarget
  input.readOnly = false
  if (/\D/.test(input.value)) input.value = ''
}

function App() {
  const [token, setToken] = useState(localStorage.getItem('campusfind-token'))
  const [profile, setProfile] = useState(JSON.parse(localStorage.getItem('campusfind-user') || 'null'))
  const [page, setPage] = useState('found')
  const [foundItems, setFoundItems] = useState([])
  const [foundMatches, setFoundMatches] = useState([])
  const [lostMatches, setLostMatches] = useState([])
  const [notice, setNotice] = useState('')
  const [authMode, setAuthMode] = useState('login')
  const [showPassword, setShowPassword] = useState(false)
  const [otpEmail, setOtpEmail] = useState('')
  const [resetEmail, setResetEmail] = useState('')
  const [registrationEmail, setRegistrationEmail] = useState('')
  const [loginEmail, setLoginEmail] = useState('')
  const [selectedCategory, setSelectedCategory] = useState(ITEM_CATEGORIES[0])
  const [searchTerm, setSearchTerm] = useState('')
  const [activeClaim, setActiveClaim] = useState(null)
  const [claimQuestions, setClaimQuestions] = useState([])

  const headers = useCallback((json = false) => {
    const value = json ? { 'Content-Type': 'application/json' } : {}
    if (token) value.Authorization = `Bearer ${token}`
    return value
  }, [token])

  const api = useCallback(async (path, options = {}) => {
    const response = await fetch(API + path, options)
    if (!response.ok) {
      if (response.status === 401 && !path.startsWith('/api/auth/')) {
        localStorage.removeItem('campusfind-token')
        localStorage.removeItem('campusfind-user')
        setToken(null)
        setProfile(null)
        setNotice('Your session expired. Please sign in again.')
        throw new Error('Your session expired. Please sign in again.')
      }
      const body = await response.text()
      let message = body
      try {
        const error = JSON.parse(body)
        message = error.message || error.error || body
      } catch {
        // Keep plain-text API errors readable.
      }
      throw new Error(message || `Request failed (${response.status})`)
    }
    return response.status === 204 ? null : response.json()
  }, [])

  const loadFound = useCallback(async () => {
    try {
      const data = await api('/api/found-items?size=30')
      setFoundItems(data.content || [])
    } catch (error) { setNotice(error.message) }
  }, [api])

  async function startClaim(item) {
    try {
      const claim = await api(`/api/found-items/${item.id}/claims`, {
        method: 'POST', headers: headers(true),
      })
      setActiveClaim({ ...claim, item })
      setClaimQuestions(JSON.parse(claim.verificationQuestionsJson || '[]'))
      setNotice('')
    } catch (error) { setNotice(error.message) }
  }

  async function submitAnswers(event) {
    event.preventDefault()
    const answers = [...event.currentTarget.querySelectorAll('textarea')].map(field => field.value)
    try {
      const result = await api(`/api/claims/${activeClaim.id}/answers`, {
        method: 'POST', headers: headers(true), body: JSON.stringify({ answers }),
      })
      setActiveClaim({ ...activeClaim, ...result })
    } catch (error) { setNotice(error.message) }
  }

  useEffect(() => {
    let cancelled = false
    async function loadInitialFeed() {
      try {
        const data = await api('/api/found-items?size=30')
        if (!cancelled) setFoundItems(data.content || [])
      } catch (error) {
        if (!cancelled) setNotice(error.message)
      }
    }
    void loadInitialFeed()
    return () => { cancelled = true }
  }, [api])

  function logout() {
    localStorage.removeItem('campusfind-token')
    localStorage.removeItem('campusfind-user')
    setToken(null); setProfile(null)
  }

  async function submitAuth(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const result = await api('/api/auth/login', {
        method: 'POST',
        headers: headers(true),
        body: JSON.stringify({ email: form.get('email'), password: form.get('password') }),
      })
      completeSignIn(result)
    } catch (error) { setNotice(error.message) }
  }

  async function requestRegistrationOtp(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const password = form.get('password')
    if (password !== form.get('confirmPassword')) {
      setNotice('Passwords do not match')
      return
    }
    const email = form.get('email')
    try {
      const result = await api('/api/auth/request-registration-otp', {
        method: 'POST',
        headers: headers(true),
        body: JSON.stringify({
          fullName: form.get('fullName'),
          email,
          password,
          confirmPassword: form.get('confirmPassword'),
          rollNumber: form.get('rollNumber'),
        }),
      })
      setRegistrationEmail(email)
      setAuthMode('register-verify')
      setNotice(result.message)
    } catch (error) { setNotice(error.message) }
  }

  async function verifyRegistrationOtp(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const result = await api('/api/auth/verify-registration-otp', {
        method: 'POST',
        headers: headers(true),
        body: JSON.stringify({ email: registrationEmail, otp: form.get('otp') }),
      })
      completeSignIn(result)
      setNotice('Account created and signed in successfully')
    } catch (error) { setNotice(error.message) }
  }

  function completeSignIn(result) {
    localStorage.setItem('campusfind-token', result.accessToken)
    localStorage.setItem('campusfind-user', JSON.stringify(result.user))
    setToken(result.accessToken); setProfile(result.user); setNotice('Welcome to CampusFind')
  }

  async function requestLoginOtp(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = form.get('email')
    try {
      const result = await api('/api/auth/request-login-otp', {
        method: 'POST', headers: headers(true), body: JSON.stringify({ email }),
      })
      setOtpEmail(email)
      setNotice(result.message)
      setAuthMode('login-otp-verify')
    } catch (error) { setNotice(error.message) }
  }

  async function verifyLoginOtp(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const result = await api('/api/auth/login-otp', {
        method: 'POST', headers: headers(true),
        body: JSON.stringify({ email: otpEmail, otp: form.get('otp') }),
      })
      completeSignIn(result)
    } catch (error) { setNotice(error.message) }
  }

  async function requestPasswordReset(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = form.get('email')
    try {
      const result = await api('/api/auth/forgot-password', {
        method: 'POST', headers: headers(true), body: JSON.stringify({ email }),
      })
      setResetEmail(email)
      setNotice(result.message)
      setAuthMode('reset-password')
    } catch (error) { setNotice(error.message) }
  }

  async function resetPassword(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const result = await api('/api/auth/reset-password', {
        method: 'POST', headers: headers(true),
        body: JSON.stringify({
          email: resetEmail,
          otp: form.get('otp'),
          newPassword: form.get('newPassword'),
        }),
      })
      setNotice(result.message)
      setAuthMode('login')
    } catch (error) { setNotice(error.message) }
  }

  async function submitFound(event) {
    event.preventDefault()
    const formElement = event.currentTarget
    const form = new FormData(formElement)
    setFoundMatches([])
    const foundAt = form.get('foundAt')
    if (foundAt) form.set('foundAt', new Date(foundAt).toISOString())
    else form.delete('foundAt')
    try {
      const item = await api('/api/found-items', { method: 'POST', headers: headers(), body: form })
      formElement.reset()
      loadFound()
      setPage('found')
      try {
        const matches = (await api(`/api/found-items/${item.id}`)).matches || []
        setFoundMatches(matches)
        setNotice(item.status === 'PENDING_DROP_OFF'
          ? `Found item is listed. ${matches.length} potential lost reports matched. Claimants can work with you while you hold it.`
          : `Found item reported. ${matches.length} potential lost reports matched.`)
      } catch (error) {
        setNotice(`Found item reported, but potential matches could not be loaded: ${error.message}`)
      }
    } catch (error) { setNotice(error.message) }
  }

  async function submitLost(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const body = {
      category: form.get('category'), subtype: form.get('subtype') || 'UNKNOWN',
      brand: form.get('brand') || 'UNKNOWN', primaryColor: form.get('primaryColor') || 'UNKNOWN',
      description: form.get('description'), lostLocation: form.get('lostLocation'),
      lostAt: new Date(form.get('lostAt')).toISOString(),
    }
    try {
      const result = await api('/api/lost-items', {
        method: 'POST', headers: headers(true), body: JSON.stringify(body),
      })
      setLostMatches(result.matches || [])
      setNotice(`Lost report created. ${result.matches?.length || 0} potential matches found.`)
    } catch (error) { setNotice(error.message) }
  }

  if (!token) return (
    <main className="auth-shell">
      <section className="auth-brand">
        <div className="brand-mark">CF</div>
        <h1>Campus<span>Find</span></h1>
        <p>Lost it. Found it. Returned safely.</p>
      </section>
      <section className="auth-card">
        {(authMode === 'login' || authMode === 'register') ? (
          <>
            <div className="auth-tabs">
              <button className={authMode === 'login' ? 'active' : ''} onClick={() => { setAuthMode('login'); setNotice('') }}>Sign in</button>
              <button className={authMode === 'register' ? 'active' : ''} onClick={() => { setAuthMode('register'); setNotice('') }}>Create account</button>
            </div>
            <form onSubmit={authMode === 'register' ? requestRegistrationOtp : submitAuth}>
              {authMode === 'register' && (
                <>
                  <label>Full name<input name="fullName" required /></label>
                  <label>Roll number<input name="rollNumber" placeholder="Optional" /></label>
                </>
              )}
              <label>College email<input name="email" type="email" required placeholder="you@college.edu" value={authMode === 'login' ? loginEmail : undefined} onChange={authMode === 'login' ? (event) => setLoginEmail(event.target.value) : undefined} /></label>
              <label>Password
                <span className="password-field">
                  <input name="password" type={showPassword ? 'text' : 'password'} required minLength="8" />
                  <button
                    className="password-toggle"
                    type="button"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    aria-pressed={showPassword}
                    onClick={() => setShowPassword(!showPassword)}
                  >
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                      <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7z" />
                      <circle cx="12" cy="12" r="3" />
                      {showPassword && <path d="m3 3 18 18" />}
                    </svg>
                  </button>
                </span>
              </label>
              {authMode === 'register' && <label>Retype password<input name="confirmPassword" type="password" required minLength="8" /></label>}
              <button className="primary" type="submit">{authMode === 'login' ? 'Sign in' : 'Send verification code'}</button>
            </form>
            {authMode === 'login' && <div className="auth-links">
              <button onClick={() => { setAuthMode('login-otp-request'); setNotice('') }}>Sign in with email code</button>
              <button onClick={() => { setAuthMode('forgot-password'); setNotice('') }}>Forgot password?</button>
            </div>}
          </>
        ) : (
          <>
            <h2 className="auth-flow-title">
              {authMode === 'login-otp-request' ? 'Sign in with email code'
                : authMode === 'login-otp-verify' ? 'Enter your sign-in code'
                  : authMode === 'forgot-password' ? 'Reset your password'
                    : authMode === 'reset-password' ? 'Choose a new password'
                      : 'Verify your student email'}
            </h2>
            {authMode === 'register-verify' && <form onSubmit={verifyRegistrationOtp}>
              <p className="auth-hint">Enter the 6-digit verification code sent to your email.</p>
              <label>Verification code<input name="otp" type="tel" autoComplete="one-time-code" inputMode="numeric" pattern="[0-9]{6}" maxLength="6" readOnly onFocus={prepareOtpInput} onInput={rejectNonNumericOtp} required /></label>
              <button className="primary" type="submit">Verify email and create account</button>
            </form>}
            {authMode === 'login-otp-request' && <form onSubmit={requestLoginOtp}>
              <label>College email<input name="email" type="email" required placeholder="you@college.edu" /></label>
              <button className="primary" type="submit">Send sign-in code</button>
            </form>}
            {authMode === 'login-otp-verify' && <form onSubmit={verifyLoginOtp}>
              <p className="auth-hint">Enter the 6-digit code sent to your email.</p>
              <label>Verification code<input name="otp" type="tel" autoComplete="one-time-code" inputMode="numeric" pattern="[0-9]{6}" maxLength="6" readOnly onFocus={prepareOtpInput} onInput={rejectNonNumericOtp} required /></label>
              <button className="primary" type="submit">Verify and sign in</button>
            </form>}
            {authMode === 'forgot-password' && <form onSubmit={requestPasswordReset}>
              <label>College email<input name="email" type="email" required placeholder="you@college.edu" /></label>
              <button className="primary" type="submit">Send reset code</button>
            </form>}
            {authMode === 'reset-password' && <form onSubmit={resetPassword}>
              <p className="auth-hint">Enter the reset code sent to your email.</p>
              <label>Reset code<input name="otp" type="tel" autoComplete="one-time-code" inputMode="numeric" pattern="[0-9]{6}" maxLength="6" readOnly onFocus={prepareOtpInput} onInput={rejectNonNumericOtp} required /></label>
              <label>New password<input name="newPassword" type="password" minLength="8" maxLength="128" required /></label>
              <button className="primary" type="submit">Set new password</button>
            </form>}
            <button className="text-button" onClick={() => { setAuthMode('login'); setNotice('') }}>Back to sign in</button>
          </>
        )}
        {notice && <p className="notice">{notice}</p>}
      </section>
    </main>
  )

  return (
    <div className="app-shell">
      <aside>
        <div className="side-brand"><div className="brand-mark">CF</div><strong>CampusFind</strong></div>
        <nav>
          <button className={page === 'found' ? 'active' : ''} onClick={() => { setPage('found'); void loadFound() }}>Found items</button>
          <button className={page === 'report-found' ? 'active' : ''} onClick={() => setPage('report-found')}>Report found</button>
          <button className={page === 'report-lost' ? 'active' : ''} onClick={() => setPage('report-lost')}>Report lost</button>
          <button className={page === 'profile' ? 'active' : ''} onClick={() => setPage('profile')}>My profile</button>
          {(profile?.role === 'STAFF' || profile?.role === 'ADMIN') && (
            <button className={page === 'staff' ? 'active' : ''} onClick={() => setPage('staff')}>Staff desk</button>
          )}
        </nav>
        <button className="logout" onClick={logout}>Sign out</button>
      </aside>
      <main>
        <header>
          <div><p>Campus lost & found</p><h1>{page === 'profile' ? 'My profile' : page === 'found' ? 'Found items' : page === 'report-found' ? 'Report a found item' : page === 'report-lost' ? 'Report a lost item' : 'Staff desk console'}</h1></div>
          <button className="avatar profile-trigger" type="button" onClick={() => setPage('profile')} aria-label="View profile">
            {profile?.fullName?.charAt(0) || 'U'}<span>{profile?.fullName}</span>
          </button>
        </header>
        {notice && <div className="notice-bar">{notice}<button onClick={() => setNotice('')}>×</button></div>}

        {page === 'profile' && <ProfilePage api={api} headers={headers} setNotice={setNotice} />}

        {page === 'found' && (
          <section>
            <div className="toolbar">
              <input value={searchTerm} placeholder="Search items..." onChange={(event) => setSearchTerm(event.target.value)} />
              <button onClick={loadFound}>Refresh</button>
            </div>
            {foundMatches.length > 0 && <div className="item-grid matches">
              {foundMatches.map(match => <article className="item-card" key={match.id}>
                <span className="score">{match.score}% match</span><h3>Potential lost report</h3>
                <p>{match.summary || 'No description available.'}</p>
                <div className="meta"><span>{match.category}</span><span>{match.lostLocation}</span></div>
              </article>)}
            </div>}
            <div className="item-grid">
              {foundItems.filter(item => `${item.publicSummary || ''} ${item.category} ${item.brand} ${item.subtype} ${item.foundLocation}`
                .toLowerCase().includes(searchTerm.toLowerCase())).map(item => (
                <article className="item-card" key={item.id}>
                  {item.blurredImageUrl
                    ? <img className="item-preview" src={`${API}${item.blurredImageUrl}`} alt="Blurred found-item preview" />
                    : <div className="item-preview">No preview</div>}
                  <span className="status">
                    {item.status === 'PENDING_DROP_OFF'
                      ? 'Awaiting staff receipt'
                      : item.status === 'CLAIM_APPROVED' ? 'Claim approved' : item.status}
                  </span>
                  <h3>{item.brand} {item.subtype}</h3>
                  <p>{item.publicSummary || 'Public description pending AI review.'}</p>
                  <div className="meta"><span>{item.category}</span><span>{item.foundLocation}</span></div>
                  {item.status === 'CLAIM_APPROVED'
                    ? <button className="claim-button" disabled>Claim approved — handover pending</button>
                    : <button className="claim-button" onClick={() => startClaim(item)}>This might be mine</button>}
                </article>
              ))}
              {foundItems.length === 0 && <div className="empty">No found items yet.</div>}
            </div>
          </section>
        )}

        {activeClaim && <div className="modal-backdrop" role="presentation">
          <section className="claim-modal" role="dialog" aria-modal="true" aria-labelledby="claim-title">
            <button className="modal-close" onClick={() => setActiveClaim(null)} aria-label="Close">×</button>
            <p className="eyebrow">{activeClaim.item.itemCode}</p>
            <h2 id="claim-title">Verify it belongs to you</h2>
            {activeClaim.aiDecision === 'PENDING' ? (
              <form onSubmit={submitAnswers}>
                {claimQuestions.map(question => <label key={question}>{question}
                  <textarea rows="2" required minLength="2" />
                </label>)}
                <button className="primary" type="submit">Submit answers</button>
              </form>
            ) : <p className="claim-result">
              {activeClaim.aiDecision === 'APPROVED'
                ? activeClaim.otp
                  ? `Your claim was approved. Give this one-time code to the item custodian: ${activeClaim.otp}`
                  : 'Your answers are under review. The item custodian will confirm the handover.'
                : activeClaim.aiDecision === 'NEEDS_HUMAN_REVIEW'
                  ? 'We could not verify automatically. A staff member or finder will review your claim.'
                  : 'We could not verify your claim. Please contact campus staff.'}
            </p>}
          </section>
        </div>}

        {page === 'report-found' && (
          <form className="report-form" onSubmit={submitFound}>
            <label>Item photo<input type="file" name="image" accept="image/*" capture="environment" required /></label>
            <div className="form-grid">
              <label>Category<select name="category" required onChange={(event) => setSelectedCategory(event.target.value)}>{ITEM_CATEGORIES.map(v => <option key={v}>{v}</option>)}</select></label>
              <label>Subtype<input name="subtype" placeholder="Phone, laptop, etc." /></label>
              <label>Brand<input name="brand" /></label>
              <label>Primary color<input name="primaryColor" /></label>
              <label>Found location<input name="foundLocation" required /></label>
              <label>Found at<input name="foundAt" type="datetime-local" /></label>
            </div>
            {!isIdBased(selectedCategory) && <label>Private details — hidden from public feed<textarea name="notes" rows="4" placeholder="Unique marks, contents, serial details..." /></label>}
            {isIdBased(selectedCategory) && <label>Document number hint (optional)<input name="rollHint" placeholder="ID, PAN, or certificate number" /></label>}
            <fieldset><legend>Custody</legend>
              <label><input type="radio" name="custodyHolder" value="FINDER" defaultChecked /> Keep with me</label>
              <label><input type="radio" name="custodyHolder" value="SECURITY_DESK" /> Security Desk</label>
              <label><input type="radio" name="custodyHolder" value="ADMIN_BLOCK" /> Admin Block</label>
            </fieldset>
            <button className="primary" type="submit">Submit found report</button>
          </form>
        )}

        {page === 'report-lost' && (
          <section>
            <form className="report-form" onSubmit={submitLost}>
              <div className="form-grid">
                <label>Category<select name="category" required>{ITEM_CATEGORIES.map(v => <option key={v}>{v}</option>)}</select></label>
                <label>Subtype<input name="subtype" /></label>
                <label>Brand<input name="brand" /></label>
                <label>Primary color<input name="primaryColor" /></label>
                <label>Lost location<input name="lostLocation" required /></label>
                <label>Lost at<input name="lostAt" type="datetime-local" required /></label>
              </div>
              <label>Description<textarea name="description" rows="4" required /></label>
              <button className="primary" type="submit">Find matches</button>
            </form>
            {lostMatches.length > 0 && <div className="item-grid matches">
              {lostMatches.map(match => <article className="item-card" key={match.id}>
                <span className="score">{match.score}% match</span><h3>{match.itemCode}</h3>
                <p>{match.publicSummary || 'No public summary yet.'}</p><div className="meta"><span>{match.foundLocation}</span></div>
              </article>)}
            </div>}
          </section>
        )}

        {page === 'staff' && <StaffDesk headers={headers} api={api} setNotice={setNotice} />}
      </main>
    </div>
  )
}

function ProfilePage({ api, headers, setNotice }) {
  const [profileData, setProfileData] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [refreshKey, setRefreshKey] = useState(0)
  const [updatingLostReportId, setUpdatingLostReportId] = useState(null)

  useEffect(() => {
    let cancelled = false
    api('/api/users/me', { headers: headers() })
      .then(data => { if (!cancelled) setProfileData(data) })
      .catch(requestError => { if (!cancelled) setError(requestError.message) })
      .finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [api, headers, refreshKey])

  async function markLostReportFound(id) {
    setUpdatingLostReportId(id)
    try {
      await api(`/api/lost-items/${id}/found`, { method: 'PATCH', headers: headers() })
      setProfileData(current => ({
        ...current,
        history: current.history.map(activity =>
          activity.type === 'LOST_REPORT' && activity.id === id
            ? { ...activity, status: 'FOUND' }
            : activity),
      }))
      setNotice('Lost report marked as found.')
    } catch (requestError) {
      setNotice(requestError.message)
    } finally {
      setUpdatingLostReportId(null)
    }
  }

  if (loading) return <section className="profile-message">Loading your profile…</section>
  if (error) return (
    <section className="profile-message">
      <p>{error}</p>
      <button className="profile-retry" type="button" onClick={() => {
        setLoading(true)
        setError('')
        setRefreshKey(key => key + 1)
      }}>Try again</button>
    </section>
  )

  return (
    <section className="profile-page">
      <section className="profile-card" aria-labelledby="profile-name">
        <div className="profile-overview">
          <div className="profile-avatar" aria-hidden="true">{profileData.fullName?.charAt(0) || 'U'}</div>
          <div>
            <h2 id="profile-name">{profileData.fullName}</h2>
            <p>{displayLabel(profileData.role)}</p>
          </div>
        </div>
        <dl className="profile-details">
          <div><dt>Email address</dt><dd>{profileData.email}</dd></div>
          <div><dt>Roll number</dt><dd>{displayLabel(profileData.rollNumber)}</dd></div>
          <div><dt>Member since</dt><dd>{new Date(profileData.memberSince).toLocaleDateString()}</dd></div>
        </dl>
      </section>

      <section className="history-card" aria-labelledby="history-title">
        <h2 id="history-title">Activity history</h2>
        {profileData.history.length === 0
          ? <p className="history-empty">Your lost reports, found reports, and claims will appear here.</p>
          : <div className="history-list">
            {profileData.history.map(activity => (
              <article className="history-entry" key={`${activity.type}-${activity.id}`}>
                <div>
                  <span className="activity-type">{displayLabel(activity.type)}</span>
                  <h3>{activity.itemLabel || (activity.itemCode
                    ? `${activity.type === 'CLAIM' ? 'Claim for' : 'Item'} ${activity.itemCode}`
                    : 'Lost item report')}</h3>
                  {activity.itemCode && activity.itemLabel && <p className="history-entry-code">Code: {activity.itemCode}</p>}
                  <p>{displayLabel(activity.category)} · {activity.location}</p>
                  <time dateTime={activity.occurredAt}>{new Date(activity.occurredAt).toLocaleString()}</time>
                  {activity.type === 'LOST_REPORT' && activity.status === 'OPEN' && (
                    <button className="mark-found-button" type="button"
                      disabled={updatingLostReportId === activity.id}
                      onClick={() => markLostReportFound(activity.id)}>
                      {updatingLostReportId === activity.id ? 'Updating…' : 'Mark as found'}
                    </button>
                  )}
                </div>
                <span className="status">{displayLabel(activity.status)}</span>
              </article>
            ))}
          </div>}
      </section>
    </section>
  )
}

function StaffDesk({ headers, api, setNotice }) {
  const [items, setItems] = useState([])
  useEffect(() => {
    api('/api/staff/items').then(setItems).catch(error => setNotice(error.message))
  }, [api, setNotice])

  async function receive(id) {
    try {
      await api(`/api/staff/items/${id}/receive`, { method: 'POST', headers: headers(true) })
      setItems(items.filter(item => item.id !== id))
      setNotice('Item received into staff custody.')
    } catch (error) { setNotice(error.message) }
  }

  return <div className="staff-list">
    {items.map(item => <article key={item.id}>
      <div><span>{item.itemCode}</span><h3>{item.brand} {item.subtype}</h3><p>{item.foundLocation}</p></div>
      <button onClick={() => receive(item.id)}>Receive item</button>
    </article>)}
    {items.length === 0 && <div className="empty">No pending desk items.</div>}
  </div>
}

export default App
