async function request(path, options = {}) {
  let response
  try {
    response = await fetch(path, {
      ...options,
      headers: {
        Accept: 'application/json',
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(options.headers || {})
      }
    })
  } catch {
    const error = new Error('The billing service is not reachable.')
    error.status = 0
    throw error
  }

  const text = await response.text()
  let body = null
  if (text) {
    try {
      body = JSON.parse(text)
    } catch {
      body = null
    }
  }
  if (!response.ok) {
    const error = new Error(body?.message || `Request failed (${response.status})`)
    error.status = response.status
    throw error
  }
  return body
}

export const api = {
  listCustomers(name) {
    const query = name && name.trim() ? `?name=${encodeURIComponent(name.trim())}` : ''
    return request(`/customers${query}`)
  },
  createCustomer(name) {
    return request('/customers', { method: 'POST', body: JSON.stringify({ name }) })
  },
  getCustomer(id) {
    return request(`/customers/${id}`)
  },
  listTransactions(id) {
    return request(`/customers/${id}/transactions`)
  },
  recordTransaction(id, payload) {
    return request(`/customers/${id}/transactions`, {
      method: 'POST',
      body: `{"type":${JSON.stringify(payload.type)},"amount":${payload.amount},"date":${JSON.stringify(payload.date)}}`
    })
  },
  getBalance(id, month) {
    return request(`/customers/${id}/balances/${month}`)
  },
  setBalance(id, month, averageBalance) {
    return request(`/customers/${id}/balances/${month}`, {
      method: 'PUT',
      body: `{"averageBalance":${averageBalance}}`
    })
  },
  listInvoices(id) {
    return request(`/customers/${id}/invoices`)
  },
  getInvoice(id) {
    return request(`/invoices/${id}`)
  },
  runBilling(month) {
    return request('/billing-runs', { method: 'POST', body: JSON.stringify({ month }) })
  }
}
