import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout.jsx'
import BillingRun from './pages/BillingRun.jsx'
import CustomerDetail from './pages/CustomerDetail.jsx'
import Customers from './pages/Customers.jsx'
import Invoice from './pages/Invoice.jsx'

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Navigate to="/customers" replace />} />
        <Route path="/customers" element={<Customers />} />
        <Route path="/customers/:id" element={<CustomerDetail />} />
        <Route path="/billing" element={<BillingRun />} />
        <Route path="/invoices/:id" element={<Invoice />} />
      </Route>
    </Routes>
  )
}
