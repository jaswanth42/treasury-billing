import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { Empty, ErrorNote, Loading } from '../components/Status.jsx'

export default function Customers() {
  const [query, setQuery] = useState('')
  const [customers, setCustomers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [name, setName] = useState('')
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  useEffect(() => {
    let cancelled = false
    const handle = setTimeout(() => {
      setLoading(true)
      setError('')
      api.listCustomers(query)
        .then((rows) => {
          if (!cancelled) {
            setCustomers(rows)
          }
        })
        .catch((err) => {
          if (!cancelled) {
            setError(err.message)
            setCustomers([])
          }
        })
        .finally(() => {
          if (!cancelled) {
            setLoading(false)
          }
        })
    }, 250)
    return () => {
      cancelled = true
      clearTimeout(handle)
    }
  }, [query])

  async function addCustomer(event) {
    event.preventDefault()
    setFormError('')
    setSaving(true)
    try {
      await api.createCustomer(name.trim())
      setName('')
      setQuery('')
      const rows = await api.listCustomers('')
      setCustomers(rows)
    } catch (err) {
      setFormError(err.message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <h1>Customers</h1>
      <p className="lede">Add a business customer, or search the list by name.</p>

      <section className="card">
        <form onSubmit={addCustomer}>
          <label htmlFor="customer-name">Name</label>
          <div className="row">
            <input
              id="customer-name"
              value={name}
              maxLength={200}
              required
              onChange={(event) => setName(event.target.value)}
            />
            <button type="submit" disabled={saving}>{saving ? 'Adding…' : 'Add customer'}</button>
          </div>
          <ErrorNote message={formError} />
        </form>
      </section>

      <section className="card">
        <label htmlFor="customer-search">Search by name</label>
        <input
          id="customer-search"
          value={query}
          placeholder="Type a name"
          onChange={(event) => setQuery(event.target.value)}
        />
        {loading && <Loading label="Loading customers…" />}
        <ErrorNote message={error} />
        {!loading && !error && customers.length === 0 && (
          <Empty>{query.trim() ? 'No customers match that search.' : 'No customers yet.'}</Empty>
        )}
        {!loading && !error && customers.length > 0 && (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th className="num">Id</th>
              </tr>
            </thead>
            <tbody>
              {customers.map((customer) => (
                <tr key={customer.id}>
                  <td><Link to={`/customers/${customer.id}`}>{customer.name}</Link></td>
                  <td className="num">{customer.id}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </>
  )
}
