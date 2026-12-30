import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api.js'
import { Empty, ErrorNote, Loading } from '../components/Status.jsx'
import { currentMonth, formatRupees, today } from '../money.js'

export default function CustomerDetail() {
  const { id } = useParams()
  const [customer, setCustomer] = useState(null)
  const [transactions, setTransactions] = useState([])
  const [invoices, setInvoices] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [type, setType] = useState('WIRE')
  const [amount, setAmount] = useState('')
  const [date, setDate] = useState(today())
  const [txError, setTxError] = useState('')
  const [txSaving, setTxSaving] = useState(false)

  const [month, setMonth] = useState(currentMonth())
  const [balance, setBalance] = useState(null)
  const [balanceMissing, setBalanceMissing] = useState(false)
  const [balanceLoading, setBalanceLoading] = useState(true)
  const [balanceError, setBalanceError] = useState('')
  const [balanceInput, setBalanceInput] = useState('')
  const [balanceSaving, setBalanceSaving] = useState(false)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError('')
    Promise.all([api.getCustomer(id), api.listTransactions(id), api.listInvoices(id)])
      .then(([loaded, rows, history]) => {
        if (cancelled) {
          return
        }
        setCustomer(loaded)
        setTransactions(rows)
        setInvoices(history)
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err.message)
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false)
        }
      })
    return () => {
      cancelled = true
    }
  }, [id])

  useEffect(() => {
    if (!month) {
      return undefined
    }
    let cancelled = false
    setBalanceLoading(true)
    setBalanceError('')
    setBalance(null)
    setBalanceMissing(false)
    setBalanceInput('')
    api.getBalance(id, month)
      .then((row) => {
        if (!cancelled) {
          setBalance(row)
          setBalanceInput(String(row.averageBalance))
        }
      })
      .catch((err) => {
        if (cancelled) {
          return
        }
        if (err.status === 404 && err.message.startsWith('No average balance')) {
          setBalanceMissing(true)
          setBalanceInput('')
          return
        }
        setBalanceError(err.message)
      })
      .finally(() => {
        if (!cancelled) {
          setBalanceLoading(false)
        }
      })
    return () => {
      cancelled = true
    }
  }, [id, month])

  async function recordTransaction(event) {
    event.preventDefault()
    setTxError('')
    if (!/^\d+(\.\d{1,2})?$/.test(amount) || Number(amount) <= 0) {
      setTxError('Amount must be positive and have at most 2 decimal places.')
      return
    }
    setTxSaving(true)
    try {
      await api.recordTransaction(id, { type, amount, date })
      setAmount('')
      setTransactions(await api.listTransactions(id))
    } catch (err) {
      setTxError(err.message)
    } finally {
      setTxSaving(false)
    }
  }

  async function saveBalance(event) {
    event.preventDefault()
    setBalanceError('')
    if (!/^\d+(\.\d{1,2})?$/.test(balanceInput)) {
      setBalanceError('Average balance must be zero or positive, with at most 2 decimal places.')
      return
    }
    setBalanceSaving(true)
    try {
      const saved = await api.setBalance(id, month, balanceInput)
      setBalance(saved)
      setBalanceMissing(false)
    } catch (err) {
      setBalanceError(err.message)
    } finally {
      setBalanceSaving(false)
    }
  }

  if (loading) {
    return <Loading label="Loading customer…" />
  }
  if (error) {
    return (
      <>
        <h1>Customer</h1>
        <ErrorNote message={error} />
        <Link to="/customers">Back to customers</Link>
      </>
    )
  }

  return (
    <>
      <h1>{customer.name}</h1>
      <p className="lede">Record payments, set the average balance, and open past invoices.</p>

      <section className="card">
        <h2>Record a transaction</h2>
        <form onSubmit={recordTransaction}>
          <div className="row">
            <div>
              <label htmlFor="tx-type">Type</label>
              <select id="tx-type" value={type} onChange={(event) => setType(event.target.value)}>
                <option value="WIRE">Wire</option>
                <option value="CHEQUE">Cheque</option>
                <option value="ACH">ACH</option>
              </select>
            </div>
            <div>
              <label htmlFor="tx-amount">Amount</label>
              <input
                id="tx-amount"
                inputMode="decimal"
                value={amount}
                required
                onChange={(event) => setAmount(event.target.value)}
              />
            </div>
            <div>
              <label htmlFor="tx-date">Date</label>
              <input id="tx-date" type="date" value={date} required onChange={(event) => setDate(event.target.value)} />
            </div>
            <button type="submit" disabled={txSaving}>{txSaving ? 'Saving…' : 'Record transaction'}</button>
          </div>
          <ErrorNote message={txError} />
        </form>
        {transactions.length === 0 ? (
          <Empty>No transactions yet.</Empty>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Date</th>
                <th>Type</th>
                <th className="num">Amount</th>
              </tr>
            </thead>
            <tbody>
              {transactions.map((row) => (
                <tr key={row.id}>
                  <td>{row.date}</td>
                  <td>{row.type}</td>
                  <td className="num">{formatRupees(row.amount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="card">
        <h2>Average balance</h2>
        <form onSubmit={saveBalance}>
          <div className="row">
            <div>
              <label htmlFor="balance-month">Month</label>
              <input id="balance-month" type="month" value={month} required onChange={(event) => setMonth(event.target.value)} />
            </div>
            <div>
              <label htmlFor="balance-amount">Average balance</label>
              <input
                id="balance-amount"
                inputMode="decimal"
                value={balanceInput}
                required
                onChange={(event) => setBalanceInput(event.target.value)}
              />
            </div>
            <button type="submit" disabled={balanceSaving || balanceLoading}>{balanceSaving ? 'Saving…' : 'Set balance'}</button>
          </div>
          <ErrorNote message={balanceError} />
        </form>
        {balanceLoading && <Loading label="Loading balance…" />}
        {!balanceLoading && balanceMissing && <Empty>No average balance is recorded for {month}.</Empty>}
        {!balanceLoading && balance && (
          <p>Recorded average balance for {balance.month}: <strong>{formatRupees(balance.averageBalance)}</strong></p>
        )}
      </section>

      <section className="card">
        <h2>Invoices</h2>
        {invoices.length === 0 ? (
          <Empty>No invoices yet.</Empty>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Month</th>
                <th className="num">Gross</th>
                <th className="num">Credit</th>
                <th className="num">Amount due</th>
              </tr>
            </thead>
            <tbody>
              {invoices.map((invoice) => (
                <tr key={invoice.id}>
                  <td><Link to={`/invoices/${invoice.id}`}>{invoice.month}</Link></td>
                  <td className="num">{formatRupees(invoice.gross)}</td>
                  <td className="num">{formatRupees(invoice.credit)}</td>
                  <td className="num">{formatRupees(invoice.due)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </>
  )
}
