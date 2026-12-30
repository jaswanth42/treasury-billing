import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api.js'
import { Empty, ErrorNote, Loading } from '../components/Status.jsx'
import { formatRupees } from '../money.js'

export default function Invoice() {
  const { id } = useParams()
  const [invoice, setInvoice] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError('')
    api.getInvoice(id)
      .then((row) => {
        if (!cancelled) {
          setInvoice(row)
        }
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

  if (loading) {
    return <Loading label="Loading invoice…" />
  }
  if (error) {
    return (
      <>
        <h1>Invoice</h1>
        <ErrorNote message={error} />
        <Link to="/customers">Back to customers</Link>
      </>
    )
  }

  return (
    <>
      <p><Link to={`/customers/${invoice.customerId}`}>Back to {invoice.customerName}</Link></p>
      <h1>Invoice {invoice.month}</h1>
      <p className="lede">{invoice.customerName}</p>
      <section className="card">
        {invoice.lines.length === 0 ? (
          <Empty>This invoice has no charge lines.</Empty>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Charge</th>
                <th className="num">Quantity</th>
                <th className="num">Unit price</th>
                <th className="num">Total</th>
              </tr>
            </thead>
            <tbody>
              {invoice.lines.map((line) => (
                <tr key={line.description}>
                  <td>{line.description}</td>
                  <td className="num">{line.quantity}</td>
                  <td className="num">{formatRupees(line.unitPrice)}</td>
                  <td className="num">{formatRupees(line.total)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        <div className="totals">
          <div><span>Gross total</span><span>{formatRupees(invoice.gross)}</span></div>
          <div><span>Earnings credit</span><span>{formatRupees(invoice.credit)}</span></div>
          <div className="due"><span>Amount due</span><span>{formatRupees(invoice.due)}</span></div>
        </div>
      </section>
    </>
  )
}
