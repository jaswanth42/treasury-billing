import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { Empty, ErrorNote, Loading } from '../components/Status.jsx'
import { currentMonth, formatRupees } from '../money.js'

export default function BillingRun() {
  const [month, setMonth] = useState(currentMonth())
  const [confirming, setConfirming] = useState(false)
  const [running, setRunning] = useState(false)
  const [error, setError] = useState('')
  const [result, setResult] = useState(null)

  function askToRun(event) {
    event.preventDefault()
    setError('')
    if (!month) {
      setError('Choose a month.')
      return
    }
    setConfirming(true)
  }

  async function run() {
    setConfirming(false)
    setRunning(true)
    setError('')
    setResult(null)
    try {
      setResult(await api.runBilling(month))
    } catch (err) {
      setError(err.message)
    } finally {
      setRunning(false)
    }
  }

  return (
    <>
      <h1>Billing run</h1>
      <p className="lede">
        Bill every customer for one month. Prices and the credit rate are set through the API. A Prices screen comes later.
      </p>

      <section className="card">
        <form onSubmit={askToRun}>
          <div className="row">
            <div>
              <label htmlFor="billing-month">Month</label>
              <input
                id="billing-month"
                type="month"
                value={month}
                required
                onChange={(event) => {
                  setMonth(event.target.value)
                  setResult(null)
                }}
              />
            </div>
            <button type="submit" disabled={running}>{running ? 'Running…' : 'Run billing'}</button>
          </div>
        </form>
        {running && <Loading label="Running billing…" />}
        <ErrorNote message={error} />
      </section>

      {result && (
        <>
          <InvoiceGroup title="Created" rows={result.created} empty="No new invoices." />
          <InvoiceGroup title="Already existing" rows={result.existing} empty="No invoices were already on file." />
          <section className="card">
            <h2>Failed</h2>
            {result.failed.length === 0 ? (
              <Empty>No customers failed.</Empty>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Customer</th>
                    <th>Message</th>
                  </tr>
                </thead>
                <tbody>
                  {result.failed.map((row) => (
                    <tr key={row.customerId}>
                      <td><Link to={`/customers/${row.customerId}`}>{row.customerName}</Link></td>
                      <td>{row.message}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </section>
        </>
      )}

      {confirming && (
        <div className="dialog-backdrop" role="presentation">
          <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
            <h2 id="confirm-title">Run billing for {month}?</h2>
            <p>
              This creates an invoice for every customer who does not already have one for {month}.
              Existing invoices stay as they are.
            </p>
            <div className="actions">
              <button type="button" className="secondary" onClick={() => setConfirming(false)}>Cancel</button>
              <button type="button" onClick={run}>Run billing</button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}

function InvoiceGroup({ title, rows, empty }) {
  return (
    <section className="card">
      <h2>{title}</h2>
      {rows.length === 0 ? (
        <Empty>{empty}</Empty>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Customer</th>
              <th>Month</th>
              <th className="num">Amount due</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((invoice) => (
              <tr key={invoice.id}>
                <td><Link to={`/customers/${invoice.customerId}`}>{invoice.customerName}</Link></td>
                <td><Link to={`/invoices/${invoice.id}`}>{invoice.month}</Link></td>
                <td className="num">{formatRupees(invoice.due)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}
