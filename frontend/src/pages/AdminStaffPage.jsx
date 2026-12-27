import React, { useCallback, useEffect, useState } from 'react';
import { adminUsersApi, parseApiError } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Alert from '../components/Alert.jsx';
import ConfirmModal from '../components/ConfirmModal.jsx';
import Modal from '../components/Modal.jsx';
import Spinner from '../components/Spinner.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

const STAFF_ROLES = ['ADMIN', 'DOCTOR', 'RECEPTIONIST'];
const ALL_ROLES = ['ADMIN', 'DOCTOR', 'RECEPTIONIST', 'PATIENT'];
const ACCOUNT_STATUSES = ['ACTIVE', 'SUSPENDED', 'INACTIVE'];
const PHONE_REGEX = /^\+?[1-9][0-9]{6,14}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const EMPTY_CREATE_FORM = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  roles: ['RECEPTIONIST'],
};

export default function AdminStaffPage() {
  const { user: currentUser } = useAuth();

  // Filter & pagination state
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [page, setPage] = useState(0);
  const pageSize = 20;

  // Data state
  const [users, setUsers] = useState([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  // Create Staff modal
  const [createOpen, setCreateOpen] = useState(false);
  const [createForm, setCreateForm] = useState(EMPTY_CREATE_FORM);
  const [createError, setCreateError] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState({});
  const [createSaving, setCreateSaving] = useState(false);

  // Edit Details modal
  const [editUser, setEditUser] = useState(null);
  const [editForm, setEditForm] = useState({ fullName: '', phone: '' });
  const [editError, setEditError] = useState('');
  const [editFieldErrors, setEditFieldErrors] = useState({});
  const [editSaving, setEditSaving] = useState(false);

  // Manage Roles modal
  const [rolesUser, setRolesUser] = useState(null);
  const [selectedRoles, setSelectedRoles] = useState([]);
  const [rolesError, setRolesError] = useState('');
  const [rolesFieldErrors, setRolesFieldErrors] = useState({});
  const [rolesSaving, setRolesSaving] = useState(false);

  // Status confirmation modal
  const [statusTarget, setStatusTarget] = useState(null); // { user, status }
  const [statusError, setStatusError] = useState('');
  const [statusSaving, setStatusSaving] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await adminUsersApi.list({
        role: roleFilter || undefined,
        accountStatus: statusFilter || undefined,
        search: appliedSearch || undefined,
        page,
        size: pageSize,
      });
      const content = Array.isArray(data?.content)
        ? data.content
        : Array.isArray(data)
          ? data
          : [];
      setUsers(content);
      setTotalElements(data?.totalElements ?? content.length);
      setTotalPages(data?.totalPages ?? 1);
    } catch (err) {
      setError(parseApiError(err).message || 'Unable to load users.');
    } finally {
      setLoading(false);
    }
  }, [roleFilter, statusFilter, appliedSearch, page]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setPage(0);
    setAppliedSearch(searchInput.trim());
  };

  const handleClearFilters = () => {
    setRoleFilter('');
    setStatusFilter('');
    setSearchInput('');
    setAppliedSearch('');
    setPage(0);
  };

  // --- Create Staff ---
  const openCreateModal = () => {
    setCreateForm(EMPTY_CREATE_FORM);
    setCreateError('');
    setCreateFieldErrors({});
    setCreateOpen(true);
  };
  const handleCloseCreate = useCallback(() => setCreateOpen(false), []);
  const handleCloseEdit = useCallback(() => setEditUser(null), []);
  const handleCloseRoles = useCallback(() => setRolesUser(null), []);

  const toggleCreateRole = (role) => {
    setCreateForm((prev) => ({
      ...prev,
      roles: prev.roles.includes(role)
        ? prev.roles.filter((r) => r !== role)
        : [...prev.roles, role],
    }));
  };

  const handleCreateSubmit = async (e) => {
    e.preventDefault();
    if (createSaving) return;
    setCreateError('');
    setCreateFieldErrors({});

    const trimmedName = createForm.fullName.trim();
    const trimmedEmail = createForm.email.trim();
    const normalizedPhone = createForm.phone.replace(/[\s\-()]/g, '').trim();

    const errs = {};
    if (!trimmedName) errs.fullName = 'Full name is required.';
    if (!trimmedEmail) {
      errs.email = 'Email is required.';
    } else if (!EMAIL_REGEX.test(trimmedEmail)) {
      errs.email = 'Enter a valid email address.';
    }
    if (normalizedPhone && !PHONE_REGEX.test(normalizedPhone)) {
      errs.phone = 'Enter a valid phone number (7–15 digits, optional +).';
    }
    if (!createForm.password || createForm.password.length < 8) {
      errs.password = 'Password must be at least 8 characters.';
    }
    if (createForm.roles.length === 0) {
      errs.roles = 'Select at least one staff role.';
    }

    if (Object.keys(errs).length > 0) {
      setCreateFieldErrors(errs);
      return;
    }

    setCreateSaving(true);
    try {
      const created = await adminUsersApi.create({
        fullName: trimmedName,
        email: trimmedEmail,
        phone: normalizedPhone || null,
        password: createForm.password,
        roles: createForm.roles,
      });
      setCreateOpen(false);
      setBanner(`Staff account created for ${created?.name || trimmedEmail}.`);
      await loadUsers();
    } catch (err) {
      const parsed = parseApiError(err);
      setCreateError(parsed.message || 'Unable to create staff account.');
      setCreateFieldErrors(parsed.fieldErrors || {});
    } finally {
      setCreateSaving(false);
    }
  };

  // --- Edit Details ---
  const openEditModal = (u) => {
    setEditUser(u);
    setEditForm({ fullName: u.name || '', phone: u.phone || '' });
    setEditError('');
    setEditFieldErrors({});
  };

  const handleEditSubmit = async (e) => {
    e.preventDefault();
    if (!editUser || editSaving) return;
    setEditError('');
    setEditFieldErrors({});

    const trimmedName = editForm.fullName.trim();
    const normalizedPhone = editForm.phone.replace(/[\s\-()]/g, '').trim();
    const errs = {};
    if (!trimmedName) errs.fullName = 'Full name is required.';
    if (normalizedPhone && !PHONE_REGEX.test(normalizedPhone)) {
      errs.phone = 'Enter a valid phone number (7–15 digits, optional +).';
    }
    if (Object.keys(errs).length > 0) {
      setEditFieldErrors(errs);
      return;
    }

    setEditSaving(true);
    try {
      const updated = await adminUsersApi.update(editUser.id, {
        fullName: trimmedName,
        phone: normalizedPhone || null,
      });
      setEditUser(null);
      setBanner(`Updated details for ${updated?.name || trimmedName}.`);
      await loadUsers();
    } catch (err) {
      const parsed = parseApiError(err);
      setEditError(parsed.message || 'Unable to update user.');
      setEditFieldErrors(parsed.fieldErrors || {});
    } finally {
      setEditSaving(false);
    }
  };

  // --- Manage Roles ---
  const openRolesModal = (u) => {
    setRolesUser(u);
    setSelectedRoles(Array.isArray(u.roles) ? [...u.roles] : []);
    setRolesError('');
    setRolesFieldErrors({});
  };

  const toggleAssignedRole = (role) => {
    setSelectedRoles((prev) =>
      prev.includes(role) ? prev.filter((r) => r !== role) : [...prev, role]
    );
  };

  const handleRolesSubmit = async (e) => {
    e.preventDefault();
    if (!rolesUser || rolesSaving) return;
    setRolesError('');
    setRolesFieldErrors({});

    if (selectedRoles.length === 0) {
      setRolesFieldErrors({ roles: 'At least one role is required.' });
      return;
    }

    setRolesSaving(true);
    try {
      const updated = await adminUsersApi.updateRoles(rolesUser.id, selectedRoles);
      setRolesUser(null);
      setBanner(`Updated roles for ${updated?.name || rolesUser.email}.`);
      await loadUsers();
    } catch (err) {
      const parsed = parseApiError(err);
      setRolesError(parsed.message || 'Unable to update roles.');
      setRolesFieldErrors(parsed.fieldErrors || {});
    } finally {
      setRolesSaving(false);
    }
  };

  // --- Status Change ---
  const openStatusConfirm = (u, status) => {
    setStatusTarget({ user: u, status });
    setStatusError('');
  };

  const handleStatusConfirm = async () => {
    if (!statusTarget || statusSaving) return;
    setStatusSaving(true);
    setStatusError('');
    try {
      const updated = await adminUsersApi.updateStatus(
        statusTarget.user.id,
        statusTarget.status
      );
      setStatusTarget(null);
      setBanner(
        `Account status for ${updated?.name || statusTarget.user.email} changed to ${statusTarget.status}.`
      );
      await loadUsers();
    } catch (err) {
      setStatusError(parseApiError(err).message || 'Unable to update account status.');
    } finally {
      setStatusSaving(false);
    }
  };

  const hasActiveFilters = Boolean(roleFilter || statusFilter || appliedSearch);
  const startIdx = totalElements === 0 ? 0 : page * pageSize + 1;
  const endIdx = Math.min((page + 1) * pageSize, totalElements);

  return (
    <main className="container">
      <section className="card">
        <div className="row-between">
          <div>
            <h1>Staff &amp; User Management</h1>
            <p className="muted" style={{ marginBottom: 0 }}>
              Provision staff accounts, manage roles, and control account access (ADMIN only).
            </p>
          </div>
          <button type="button" className="btn btn-primary" onClick={openCreateModal}>
            Create staff account
          </button>
        </div>

        <form className="filter-bar section-gap" onSubmit={handleSearchSubmit}>
          <div className="form-field filter-search">
            <label htmlFor="staff-search">Search name or email</label>
            <input
              id="staff-search"
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="e.g. dr.sharma@clinic.local"
            />
          </div>

          <div className="form-field">
            <label htmlFor="staff-role-filter">Role</label>
            <select
              id="staff-role-filter"
              value={roleFilter}
              onChange={(e) => {
                setRoleFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">All roles</option>
              {ALL_ROLES.map((r) => (
                <option key={r} value={r}>
                  {r}
                </option>
              ))}
            </select>
          </div>

          <div className="form-field">
            <label htmlFor="staff-status-filter">Status</label>
            <select
              id="staff-status-filter"
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">All statuses</option>
              {ACCOUNT_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>

          <div className="filter-actions">
            <button type="submit" className="btn btn-secondary">
              Search
            </button>
            {hasActiveFilters && (
              <button
                type="button"
                className="btn btn-secondary"
                onClick={handleClearFilters}
              >
                Clear
              </button>
            )}
          </div>
        </form>

        {error && (
          <Alert variant="error" onRetry={loadUsers} className="section-gap">
            {error}
          </Alert>
        )}
        {banner && (
          <Alert
            variant="success"
            onDismiss={() => setBanner('')}
            className="section-gap"
          >
            {banner}
          </Alert>
        )}

        <div className="section-gap">
          {loading && <Spinner label="Loading users..." />}

          {!loading && !error && users.length === 0 && (
            <div className="empty-state">
              <p>
                {hasActiveFilters
                  ? 'No users match your current filters.'
                  : 'No users found.'}
              </p>
              {hasActiveFilters && (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={handleClearFilters}
                >
                  Clear filters
                </button>
              )}
            </div>
          )}

          {!loading && users.length > 0 && (
            <>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Name</th>
                      <th>Email</th>
                      <th>Phone</th>
                      <th>Roles</th>
                      <th>Status</th>
                      <th className="text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {users.map((u) => {
                      const isSelf = currentUser?.id && u.id === currentUser.id;
                      const isActive = u.status === 'ACTIVE';
                      return (
                        <tr key={u.id}>
                          <td>
                            <strong>{u.name}</strong>
                            {isSelf && <span className="muted-inline"> (you)</span>}
                          </td>
                          <td>{u.email}</td>
                          <td className="mono">{u.phone || '—'}</td>
                          <td>
                            <div className="badge-group">
                              {(u.roles || []).map((r) => (
                                <StatusBadge key={r} value={r} />
                              ))}
                            </div>
                          </td>
                          <td>
                            <StatusBadge value={u.status} />
                          </td>
                          <td className="text-right">
                            <div className="row-actions">
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                onClick={() => openEditModal(u)}
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                onClick={() => openRolesModal(u)}
                              >
                                Roles
                              </button>
                              {isActive ? (
                                <>
                                  <button
                                    type="button"
                                    className="btn btn-danger btn-sm"
                                    onClick={() => openStatusConfirm(u, 'SUSPENDED')}
                                  >
                                    Suspend
                                  </button>
                                  <button
                                    type="button"
                                    className="btn btn-secondary btn-sm"
                                    onClick={() => openStatusConfirm(u, 'INACTIVE')}
                                  >
                                    Deactivate
                                  </button>
                                </>
                              ) : (
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm"
                                  onClick={() => openStatusConfirm(u, 'ACTIVE')}
                                >
                                  Activate
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              <div className="pagination-bar">
                <span className="muted-inline">
                  Showing {startIdx}–{endIdx} of {totalElements}
                </span>
                <div className="actions">
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={page <= 0 || loading}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </button>
                  <span className="muted-inline">
                    Page {page + 1} of {Math.max(1, totalPages)}
                  </span>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={page + 1 >= totalPages || loading}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                  </button>
                </div>
              </div>
            </>
          )}
        </div>
      </section>

      {/* Create Staff Modal */}
      <Modal
        open={createOpen}
        title="Create Staff Account"
        description="Provision a new ADMIN, DOCTOR, or RECEPTIONIST account."
        onClose={createSaving ? undefined : handleCloseCreate}
        closeOnBackdrop={!createSaving}
        footer={
          <>
            <button
              type="button"
              className="btn btn-secondary"
              disabled={createSaving}
              onClick={() => setCreateOpen(false)}
            >
              Cancel
            </button>
            <button
              type="submit"
              form="create-staff-form"
              className="btn btn-primary"
              disabled={createSaving}
            >
              {createSaving ? 'Creating...' : 'Create staff'}
            </button>
          </>
        }
      >
        <form id="create-staff-form" className="form" onSubmit={handleCreateSubmit} noValidate>
          {createError && <Alert variant="error">{createError}</Alert>}

          <div className="form-field">
            <label htmlFor="create-full-name">Full name</label>
            <input
              id="create-full-name"
              type="text"
              value={createForm.fullName}
              onChange={(e) => setCreateForm((p) => ({ ...p, fullName: e.target.value }))}
              aria-invalid={Boolean(createFieldErrors.fullName)}
            />
            {createFieldErrors.fullName && (
              <span className="field-error" role="alert">
                {createFieldErrors.fullName}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="create-email">Email</label>
            <input
              id="create-email"
              type="email"
              value={createForm.email}
              onChange={(e) => setCreateForm((p) => ({ ...p, email: e.target.value }))}
              aria-invalid={Boolean(createFieldErrors.email)}
            />
            {createFieldErrors.email && (
              <span className="field-error" role="alert">
                {createFieldErrors.email}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="create-phone">Phone (optional)</label>
            <input
              id="create-phone"
              type="tel"
              value={createForm.phone}
              onChange={(e) => setCreateForm((p) => ({ ...p, phone: e.target.value }))}
              placeholder="+919876543210"
              aria-invalid={Boolean(createFieldErrors.phone)}
            />
            {createFieldErrors.phone && (
              <span className="field-error" role="alert">
                {createFieldErrors.phone}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="create-password">Temporary password (min 8 characters)</label>
            <input
              id="create-password"
              type="password"
              value={createForm.password}
              onChange={(e) => setCreateForm((p) => ({ ...p, password: e.target.value }))}
              autoComplete="new-password"
              aria-invalid={Boolean(createFieldErrors.password)}
            />
            {createFieldErrors.password && (
              <span className="field-error" role="alert">
                {createFieldErrors.password}
              </span>
            )}
          </div>

          <fieldset className="role-fieldset">
            <legend>Staff roles</legend>
            <div className="checkbox-row">
              {STAFF_ROLES.map((role) => (
                <label key={role} className="checkbox">
                  <input
                    type="checkbox"
                    checked={createForm.roles.includes(role)}
                    onChange={() => toggleCreateRole(role)}
                  />
                  {role}
                </label>
              ))}
            </div>
            {createFieldErrors.roles && (
              <span className="field-error" role="alert">
                {createFieldErrors.roles}
              </span>
            )}
          </fieldset>
        </form>
      </Modal>

      {/* Edit User Modal */}
      <Modal
        open={Boolean(editUser)}
        title="Edit User Details"
        description={editUser ? `Update profile details for ${editUser.email}.` : ''}
        onClose={editSaving ? undefined : handleCloseEdit}
        closeOnBackdrop={!editSaving}
        footer={
          <>
            <button
              type="button"
              className="btn btn-secondary"
              disabled={editSaving}
              onClick={() => setEditUser(null)}
            >
              Cancel
            </button>
            <button
              type="submit"
              form="edit-user-form"
              className="btn btn-primary"
              disabled={editSaving}
            >
              {editSaving ? 'Saving...' : 'Save changes'}
            </button>
          </>
        }
      >
        <form id="edit-user-form" className="form" onSubmit={handleEditSubmit} noValidate>
          {editError && <Alert variant="error">{editError}</Alert>}

          <div className="form-field">
            <label htmlFor="edit-full-name">Full name</label>
            <input
              id="edit-full-name"
              type="text"
              value={editForm.fullName}
              onChange={(e) => setEditForm((p) => ({ ...p, fullName: e.target.value }))}
              aria-invalid={Boolean(editFieldErrors.fullName)}
            />
            {editFieldErrors.fullName && (
              <span className="field-error" role="alert">
                {editFieldErrors.fullName}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="edit-phone">Phone (optional)</label>
            <input
              id="edit-phone"
              type="tel"
              value={editForm.phone}
              onChange={(e) => setEditForm((p) => ({ ...p, phone: e.target.value }))}
              placeholder="+919876543210"
              aria-invalid={Boolean(editFieldErrors.phone)}
            />
            {editFieldErrors.phone && (
              <span className="field-error" role="alert">
                {editFieldErrors.phone}
              </span>
            )}
          </div>
        </form>
      </Modal>

      {/* Manage Roles Modal */}
      <Modal
        open={Boolean(rolesUser)}
        title="Manage Roles"
        description={rolesUser ? `Assign roles for ${rolesUser.name} (${rolesUser.email}).` : ''}
        onClose={rolesSaving ? undefined : handleCloseRoles}
        closeOnBackdrop={!rolesSaving}
        footer={
          <>
            <button
              type="button"
              className="btn btn-secondary"
              disabled={rolesSaving}
              onClick={() => setRolesUser(null)}
            >
              Cancel
            </button>
            <button
              type="submit"
              form="manage-roles-form"
              className="btn btn-primary"
              disabled={rolesSaving}
            >
              {rolesSaving ? 'Updating...' : 'Save roles'}
            </button>
          </>
        }
      >
        <form id="manage-roles-form" className="form" onSubmit={handleRolesSubmit} noValidate>
          {rolesError && <Alert variant="error">{rolesError}</Alert>}

          <fieldset className="role-fieldset">
            <legend>Assigned roles</legend>
            <div className="checkbox-grid">
              {ALL_ROLES.map((role) => (
                <label key={role} className="checkbox">
                  <input
                    type="checkbox"
                    checked={selectedRoles.includes(role)}
                    onChange={() => toggleAssignedRole(role)}
                  />
                  {role}
                </label>
              ))}
            </div>
            {rolesFieldErrors.roles && (
              <span className="field-error" role="alert">
                {rolesFieldErrors.roles}
              </span>
            )}
          </fieldset>
        </form>
      </Modal>

      {/* Status Confirmation Modal */}
      <ConfirmModal
        open={Boolean(statusTarget)}
        title={
          statusTarget?.status === 'SUSPENDED'
            ? 'Suspend user account?'
            : statusTarget?.status === 'INACTIVE'
              ? 'Deactivate user account?'
              : 'Activate user account?'
        }
        message={
          statusTarget?.status === 'ACTIVE'
            ? `Restore active access for ${statusTarget?.user?.name || statusTarget?.user?.email}?`
            : `Changing ${statusTarget?.user?.name || statusTarget?.user?.email} to ${statusTarget?.status} immediately revokes all active sessions for this user and blocks sign-in until reactivated.`
        }
        confirmLabel={
          statusTarget?.status === 'SUSPENDED'
            ? 'Suspend user'
            : statusTarget?.status === 'INACTIVE'
              ? 'Deactivate user'
              : 'Activate user'
        }
        variant={statusTarget?.status === 'ACTIVE' ? 'primary' : 'danger'}
        busy={statusSaving}
        error={statusError}
        onConfirm={handleStatusConfirm}
        onCancel={() => {
          if (statusSaving) return;
          setStatusTarget(null);
          setStatusError('');
        }}
      />
    </main>
  );
}
