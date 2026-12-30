import { NavLink, Outlet } from 'react-router-dom'

export default function Layout() {
  return (
    <div className="app">
      <aside>
        <p className="brand">Treasury Billing</p>
        <nav>
          <NavLink to="/customers">Customers</NavLink>
          <NavLink to="/billing">Billing</NavLink>
        </nav>
      </aside>
      <main>
        <Outlet />
      </main>
    </div>
  )
}
