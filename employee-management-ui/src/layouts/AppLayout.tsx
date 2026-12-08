import { useEffect, useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { Icon } from "../components/Icon";
import { useAuth } from "../contexts/AuthContext";
import type { UserRole } from "../types/auth";

const primaryNav = [
  {
    to: "/",
    label: "Dashboard",
    icon: "grid",
    roles: ["ADMIN", "HR", "MANAGER", "EMPLOYEE"],
  },
  {
    to: "/employees",
    label: "Employees",
    icon: "users",
    roles: ["ADMIN", "HR", "MANAGER"],
  },
  {
    to: "/departments",
    label: "Departments",
    icon: "building",
    roles: ["ADMIN", "HR", "MANAGER"],
  },
  {
    to: "/designations",
    label: "Designations",
    icon: "badge",
    roles: ["ADMIN", "HR", "MANAGER"],
  },
  {
    to: "/attendance",
    label: "Attendance",
    icon: "clock",
    roles: ["ADMIN", "HR", "MANAGER", "EMPLOYEE"],
  },
  {
    to: "/leave",
    label: "Leave management",
    icon: "plane",
    roles: ["ADMIN", "HR", "MANAGER", "EMPLOYEE"],
  },
  { to: "/accounts", label: "User accounts", icon: "user", roles: ["ADMIN"] },
] as const;

export function AppLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [navigationOpen, setNavigationOpen] = useState(false);
  const visibleNav = primaryNav.filter(
    (item) => user && (item.roles as readonly UserRole[]).includes(user.role),
  );
  const initials = (user?.fullName || user?.email || "U")
    .split(/[\s@.]+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase())
    .join("");
  const currentPage = location.pathname.startsWith("/employees/")
    ? "Employee profile"
    : location.pathname === "/employees"
      ? "Employees"
      : location.pathname === "/departments"
        ? "Departments"
        : location.pathname === "/designations"
          ? "Designations"
          : location.pathname === "/attendance"
            ? "Attendance"
            : location.pathname === "/leave"
              ? "Leave management"
              : location.pathname === "/accounts"
                ? "User accounts"
                : location.pathname === "/profile"
                  ? "My profile"
                  : location.pathname === "/settings"
                    ? "Settings"
                    : "Dashboard";

  const signOut = async () => {
    await logout();
    navigate("/login", { replace: true });
  };
  useEffect(() => {
    setNavigationOpen(false);
  }, [location.pathname]);
  useEffect(() => {
    if (!navigationOpen) return;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") setNavigationOpen(false);
    };
    window.addEventListener("keydown", closeOnEscape);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener("keydown", closeOnEscape);
    };
  }, [navigationOpen]);

  return (
    <div className={`app-shell ${navigationOpen ? "navigation-open" : ""}`}>
      {navigationOpen && (
        <button
          className="navigation-backdrop"
          aria-label="Close navigation menu"
          onClick={() => setNavigationOpen(false)}
        />
      )}
      <aside
        id="primary-navigation"
        className="sidebar"
        aria-label="Application navigation"
      >
        <NavLink
          to={
            user?.role === "EMPLOYEE"
              ? "/profile"
              : user?.role === "MANAGER"
                ? "/employees"
                : "/"
          }
          className="brand"
        >
          <span className="brand-mark">P</span>
          <span>
            People<span className="brand-light">desk</span>
          </span>
        </NavLink>
        <div className="side-label">WORKSPACE</div>
        <nav aria-label="Main navigation">
          {visibleNav.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === "/"}
              className={({ isActive }) =>
                `nav-link ${isActive ? "active" : ""}`
              }
            >
              <Icon name={item.icon} />
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="side-label settings-label">ACCOUNT</div>
        <nav aria-label="Account navigation">
          <NavLink
            to="/profile"
            className={({ isActive }) => `nav-link ${isActive ? "active" : ""}`}
          >
            <Icon name="user" />
            My Profile
          </NavLink>
          <NavLink
            to="/settings"
            className={({ isActive }) => `nav-link ${isActive ? "active" : ""}`}
          >
            <Icon name="settings" />
            Settings
          </NavLink>
        </nav>
        <button
          className="nav-link logout-link"
          onClick={() => {
            setNavigationOpen(false);
            void signOut();
          }}
        >
          <span aria-hidden="true">↪</span>Logout
        </button>
        <div className="sidebar-account">
          <span className="avatar employee-avatar">{initials}</span>
          <span>
            <strong>{user?.fullName}</strong>
            <small>{user?.role}</small>
          </span>
        </div>
      </aside>
      <main className="main-area">
        <header className="topbar">
          <button
            className="menu-toggle"
            type="button"
            aria-label={
              navigationOpen ? "Close navigation menu" : "Open navigation menu"
            }
            aria-expanded={navigationOpen}
            aria-controls="primary-navigation"
            onClick={() => setNavigationOpen((open) => !open)}
          >
            <span />
            <span />
            <span />
          </button>
          <div className="breadcrumb">
            <span>PeopleDesk</span>
            <span aria-hidden="true">/</span>
            <strong>{currentPage}</strong>
          </div>
          <span className="topbar-account">{user?.email}</span>
        </header>
        <Outlet />
      </main>
    </div>
  );
}
