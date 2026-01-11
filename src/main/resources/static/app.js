// API Base URL
const API_BASE = '/api/gdpr';

// Debounce utility to prevent excessive function calls
function debounce(func, wait) {
    let timeout;
    return function executedFunction(...args) {
        const later = () => {
            clearTimeout(timeout);
            func(...args);
        };
        clearTimeout(timeout);
        timeout = setTimeout(later, wait);
    };
}

// Initialize on page load
document.addEventListener('DOMContentLoaded', function() {
    initNavigation();
    loadDashboard();
});

// Navigation
function initNavigation() {
    const navItems = document.querySelectorAll('.nav-item');
    navItems.forEach(item => {
        item.addEventListener('click', function(e) {
            e.preventDefault();
            const pageName = this.dataset.page;
            navigateToPage(pageName);
        });
    });
}

function navigateToPage(pageName) {
    // Update navigation active state
    document.querySelectorAll('.nav-item').forEach(item => {
        item.classList.remove('active');
        if (item.dataset.page === pageName) {
            item.classList.add('active');
        }
    });

    // Update page visibility
    document.querySelectorAll('.page').forEach(page => {
        page.classList.remove('active');
    });
    document.getElementById(`${pageName}-page`).classList.add('active');

    // Update page title
    const titles = {
        'dashboard': 'Dashboard',
        'users': 'User Management',
        'operations': 'GDPR Operations',
        'runtime': 'PII Configuration',
        'audit': 'Audit Logs'
    };
    document.getElementById('page-title').textContent = titles[pageName];

    // Load page-specific data
    switch(pageName) {
        case 'dashboard':
            loadDashboard();
            break;
        case 'users':
            loadUsers();
            break;
        case 'runtime':
            loadRuntimeConfigPage();
            break;
        case 'audit':
            loadAuditLogs();
            break;
    }
}

// Dashboard Functions
async function loadDashboard() {
    try {
        // Load stats
        const [users, orders, audits, piiFields] = await Promise.all([
            fetch(`${API_BASE}/users`).then(r => r.json()),
            fetch(`${API_BASE}/orders`).then(r => r.json()),
            fetch(`${API_BASE}/audit`).then(r => r.json()),
            fetch(`${API_BASE}/config/pii-fields`).then(r => r.json())
        ]);

        document.getElementById('total-users').textContent = users.length;
        document.getElementById('total-orders').textContent = orders.length;
        document.getElementById('total-audits').textContent = audits.length;
        document.getElementById('total-pii').textContent = piiFields.count;

        // Load recent activity
        loadRecentActivity(audits.slice(0, 5));
    } catch (error) {
        console.error('Dashboard load error:', error);
        showToast('Failed to load dashboard data', 'error');
    }
}

function loadRecentActivity(audits) {
    const container = document.getElementById('recent-activity');
    if (!audits || audits.length === 0) {
        container.innerHTML = '<p class="loading">No recent activity</p>';
        return;
    }

    const operationIcons = {
        'DATA_EXPORT': 'EXP',
        'DATA_ANONYMIZATION': 'ANO',
        'DATA_DELETION': 'DEL',
        'CONSENT_GRANTED': 'CON',
        'CONSENT_REVOKED': 'REV'
    };

    container.innerHTML = audits.map(audit => {
        // Display affected entities count
        const entityCount = audit.affectedEntities ? audit.affectedEntities.length : 1;
        const entityInfo = entityCount > 1 ? ` (${entityCount} entities)` : '';

        return `
            <div class="activity-item">
                <span class="activity-icon">${operationIcons[audit.operation] || 'LOG'}</span>
                <span class="activity-text">
                    <strong>${audit.operation.replace(/_/g, ' ')}</strong> for ${audit.subjectId}${entityInfo}
                </span>
                <span class="activity-time">${formatTimestamp(audit.timestamp)}</span>
            </div>
        `;
    }).join('');
}

// Users Functions
async function loadUsers() {
    const container = document.getElementById('users-table');
    try {
        const users = await fetch(`${API_BASE}/users`).then(r => r.json());

        if (users.length === 0) {
            container.innerHTML = '<p class="loading">No users found</p>';
            return;
        }

        container.innerHTML = `
            <table>
                <thead>
                    <tr>
                        <th>User ID</th>
                        <th>Full Name</th>
                        <th>Email</th>
                        <th>Status</th>
                        <th>Login Count</th>
                        <th>Actions</th>
                    </tr>
                </thead>
                <tbody>
                    ${users.map(user => `
                        <tr>
                            <td><strong>${user.userId}</strong></td>
                            <td>${user.fullName}</td>
                            <td>${user.email}</td>
                            <td><span class="badge">${user.accountStatus}</span></td>
                            <td>${user.loginCount}</td>
                            <td class="action-buttons">
                                <button class="btn btn-success btn-sm" onclick="quickExport('${user.userId}')">Export</button>
                                <button class="btn btn-warning btn-sm" onclick="quickAnonymize('${user.userId}')">Anonymize</button>
                                <button class="btn btn-danger btn-sm" onclick="quickDelete('${user.userId}')">Delete</button>
                            </td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        `;

        // Search functionality with debouncing
        const userSearchInput = document.getElementById('user-search');
        if (userSearchInput) {
            const debouncedSearch = debounce(function(e) {
                const searchTerm = e.target.value.toLowerCase();
                const rows = container.querySelectorAll('tbody tr');
                rows.forEach(row => {
                    const text = row.textContent.toLowerCase();
                    row.style.display = text.includes(searchTerm) ? '' : 'none';
                });
            }, 300);
            userSearchInput.addEventListener('input', debouncedSearch);
        }
    } catch (error) {
        container.innerHTML = '<p class="loading">Failed to load users</p>';
        showToast('Failed to load users', 'error');
    }
}

// Quick Actions
async function quickExport(userId) {
    await exportUserData(userId);
}

async function quickAnonymize(userId) {
    showConfirmation(
        'Anonymize User Data',
        `Are you sure you want to anonymize data for <strong>${userId}</strong>?<br><br>This will replace sensitive data with anonymized values. This action can help protect user privacy while retaining data structure for analytics.`,
        'Anonymize Data',
        'btn-warning',
        async () => {
            await anonymizeUserData(userId);
            loadUsers(); // Reload users to show updated data
        }
    );
}

async function quickDelete(userId) {
    showConfirmation(
        'Delete User Data',
        `<strong>⚠️ Warning:</strong> You are about to <strong>permanently delete</strong> all data for user <strong>${userId}</strong>.<br><br>This action <strong>CANNOT be undone</strong> and will remove all associated records from the system.`,
        'Delete Permanently',
        'btn-danger',
        async () => {
            await deleteUserData(userId);
            loadUsers(); // Reload users list
        }
    );
}

// Show Add User Modal
function showAddUserModal() {
    // Clear previous values
    document.getElementById('new-user-id').value = '';
    document.getElementById('new-full-name').value = '';
    document.getElementById('new-email').value = '';
    document.getElementById('new-phone').value = '';
    document.getElementById('new-address').value = '';
    document.getElementById('new-dob').value = '';
    document.getElementById('new-ip').value = '';

    openModal('add-user-modal');
}

// Create New User
async function createNewUser() {
    // Collect form data
    const userId = document.getElementById('new-user-id').value.trim();
    const fullName = document.getElementById('new-full-name').value.trim();
    const email = document.getElementById('new-email').value.trim();
    const phone = document.getElementById('new-phone').value.trim();
    const address = document.getElementById('new-address').value.trim();
    const dob = document.getElementById('new-dob').value;
    const ip = document.getElementById('new-ip').value.trim();

    // Validate required fields
    if (!userId || !fullName || !email || !phone || !address || !dob || !ip) {
        showToast('Please fill in all required fields', 'warning');
        return;
    }

    // Validate email format
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) {
        showToast('Please enter a valid email address', 'warning');
        return;
    }

    // Validate IP address format (simple validation)
    const ipRegex = /^(\d{1,3}\.){3}\d{1,3}$/;
    if (!ipRegex.test(ip)) {
        showToast('Please enter a valid IP address', 'warning');
        return;
    }

    // Create user object
    const newUser = {
        userId: userId,
        fullName: fullName,
        email: email,
        phoneNumber: phone,
        address: address,
        dateOfBirth: dob,
        ipAddress: ip
    };

    try {
        const response = await fetch(`${API_BASE}/users`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(newUser)
        });

        const data = await response.json();

        if (response.ok) {
            showToast(`User ${userId} created successfully`, 'success');
            closeModal('add-user-modal');
            loadUsers(); // Reload users table to show new user
        } else if (response.status === 409) {
            showToast(`User ID ${userId} already exists`, 'error');
        } else {
            showToast(data.error || 'Failed to create user', 'error');
        }
    } catch (error) {
        console.error('Create user error:', error);
        showToast('Failed to create user. Please try again.', 'error');
    }
}

// GDPR Operations
async function exportUserData(userId) {
    if (!userId) {
        userId = document.getElementById('export-userid').value.trim();
    }
    if (!userId) {
        showToast('Please enter a User ID', 'warning');
        return;
    }

    try {
        const response = await fetch(`${API_BASE}/export/${userId}`);
        const data = await response.json();

        if (response.ok) {
            showExportModal(userId, data);
            showToast(`Data exported for ${userId}`, 'success');
        } else {
            showResults(JSON.stringify(data, null, 2));
            showToast(data.error || 'Export failed', 'error');
        }
    } catch (error) {
        showToast('Export request failed', 'error');
    }
}

// Wrapper function for operations page - with confirmation
function confirmAnonymizeUserData() {
    const userId = document.getElementById('anonymize-userid').value.trim();
    if (!userId) {
        showToast('Please enter a User ID', 'warning');
        return;
    }

    showConfirmation(
        'Anonymize User Data',
        `Are you sure you want to anonymize data for <strong>${userId}</strong>?<br><br><strong>⚠️ This is IRREVERSIBLE!</strong> Sensitive data will be permanently replaced with anonymized values. This action is GDPR compliant and cannot be undone.`,
        'Anonymize Data',
        'btn-warning',
        () => anonymizeUserData(userId)
    );
}

async function anonymizeUserData(userId) {
    if (!userId) {
        userId = document.getElementById('anonymize-userid').value.trim();
    }
    if (!userId) {
        showToast('Please enter a User ID', 'warning');
        return;
    }

    try {
        const response = await fetch(`${API_BASE}/anonymize/${userId}`, {
            method: 'POST'
        });
        const data = await response.json();

        if (response.ok) {
            showResults(JSON.stringify(data, null, 2));
            showToast(`Successfully anonymized data for ${userId}`, 'success');
        } else {
            showResults(JSON.stringify(data, null, 2));
            showToast(data.error || 'Anonymization failed', 'error');
        }
    } catch (error) {
        showToast('Anonymization request failed. Please try again.', 'error');
    }
}

// Wrapper function for operations page - with confirmation
function confirmDeleteUserData() {
    const userId = document.getElementById('delete-userid').value.trim();
    if (!userId) {
        showToast('Please enter a User ID', 'warning');
        return;
    }

    showConfirmation(
        'Delete User Data',
        `<strong>⚠️ Warning:</strong> You are about to <strong>permanently delete</strong> all data for user <strong>${userId}</strong>.<br><br>This action <strong>CANNOT be undone</strong> and will remove all associated records from the system.`,
        'Delete Permanently',
        'btn-danger',
        () => deleteUserData(userId)
    );
}

async function deleteUserData(userId) {
    if (!userId) {
        userId = document.getElementById('delete-userid').value.trim();
    }
    if (!userId) {
        showToast('Please enter a User ID', 'warning');
        return;
    }

    try {
        const response = await fetch(`${API_BASE}/delete/${userId}`, {
            method: 'DELETE'
        });
        const data = await response.json();

        if (response.ok) {
            showResults(JSON.stringify(data, null, 2));
            showToast(`Successfully deleted all data for ${userId}`, 'success');
        } else {
            showResults(JSON.stringify(data, null, 2));
            showToast(data.error || 'Deletion failed', 'error');
        }
    } catch (error) {
        showToast('Deletion request failed. Please try again.', 'error');
    }
}

async function manageConsent() {
    const userId = document.getElementById('consent-userid').value.trim();
    const entityType = document.getElementById('consent-entity').value.trim();
    const consent = document.getElementById('consent-grant').checked;

    if (!userId || !entityType) {
        showToast('Please enter User ID and Entity Type', 'warning');
        return;
    }

    try {
        const response = await fetch(
            `${API_BASE}/consent/${userId}?entityType=${entityType}&consent=${consent}&purpose=User consent management`,
            { method: 'POST' }
        );
        const data = await response.json();

        if (response.ok) {
            showResults(JSON.stringify(data, null, 2));
            showToast(`Consent ${consent ? 'granted' : 'revoked'} for ${userId}`, 'success');
        } else {
            showToast('Consent management failed', 'error');
        }
    } catch (error) {
        showToast('Consent request failed', 'error');
    }
}

// Runtime Configuration - NEW IMPROVED VERSION
async function loadRuntimeConfigPage() {
    await loadEntitySelector();

    // Check if there was a previously selected entity
    const lastSelectedEntity = localStorage.getItem('lastSelectedEntity');
    const entitySelector = document.getElementById('entity-selector');
    const fieldsTableContainer = document.getElementById('fields-table-container');

    if (lastSelectedEntity && entitySelector) {
        // Restore the previous selection
        entitySelector.value = lastSelectedEntity;
        await loadEntityFields();
    } else {
        // Hide the fields table if no previous selection
        if (fieldsTableContainer) {
            fieldsTableContainer.style.display = 'none';
        }
    }
}

async function loadEntitySelector() {
    try {
        const response = await fetch(`${API_BASE}/entities`);
        const data = await response.json();

        const selector = document.getElementById('entity-selector');
        selector.innerHTML = '<option value="">-- Select Entity --</option>';

        data.entities.forEach(entity => {
            const option = document.createElement('option');
            option.value = entity;
            option.textContent = entity;
            selector.appendChild(option);
        });
    } catch (error) {
        console.error('Failed to load entities', error);
        showToast('Failed to load entities', 'error');
    }
}

async function loadEntityFields() {
    const entityName = document.getElementById('entity-selector').value;

    // Hide table if no entity is selected or if empty/default option is selected
    if (!entityName || entityName === '' || entityName === '-- Select Entity --') {
        document.getElementById('fields-table-container').style.display = 'none';
        localStorage.removeItem('lastSelectedEntity'); // Clear saved selection
        return;
    }

    // Save the selected entity to remember it later
    localStorage.setItem('lastSelectedEntity', entityName);

    document.getElementById('selected-entity-name').textContent = entityName;
    document.getElementById('fields-table-container').style.display = 'block';

    try {
        const response = await fetch(`${API_BASE}/config/entity-fields/${entityName}`);
        const data = await response.json();

        const tbody = document.getElementById('fields-table-body');

        if (data.fields.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="loading">No fields found</td></tr>';
            return;
        }

        tbody.innerHTML = data.fields.map(field => {
            const isPii = field.isPii;
            const statusBadge = isPii ?
                `<span class="badge badge-success">PII</span>` :
                `<span class="badge badge-secondary">Not PII</span>`;

            // All fields can be toggled since everything is database-controlled
            const toggleButton = isPii ?
                `<button class="btn btn-danger btn-sm" onclick="toggleFieldPII('${entityName}', '${field.fieldName}', false)">Remove PII</button>` :
                `<button class="btn btn-success btn-sm" onclick="toggleFieldPII('${entityName}', '${field.fieldName}', true)">Mark as PII</button>`;

            return `
                <tr>
                    <td><strong>${field.fieldName}</strong></td>
                    <td>${field.fieldType}</td>
                    <td>${statusBadge}</td>
                    <td>${field.dataCategory || '-'}</td>
                    <td style="color: ${field.exportable ? '#0a8754' : '#999'}; font-weight: 600;">${field.exportable ? '✓' : '✗'}</td>
                    <td style="color: ${field.anonymizable ? '#0a8754' : '#999'}; font-weight: 600;">${field.anonymizable ? '✓' : '✗'}</td>
                    <td>${toggleButton}</td>
                </tr>
            `;
        }).join('');

        // Add search functionality with debouncing and null check
        const fieldSearchInput = document.getElementById('field-search');
        if (fieldSearchInput) {
            const debouncedFieldSearch = debounce(function(e) {
                const searchTerm = e.target.value.toLowerCase();
                const rows = tbody.querySelectorAll('tr');
                rows.forEach(row => {
                    const text = row.textContent.toLowerCase();
                    row.style.display = text.includes(searchTerm) ? '' : 'none';
                });
            }, 300);
            fieldSearchInput.addEventListener('input', debouncedFieldSearch);
        }

    } catch (error) {
        console.error('Failed to load fields', error);
        showToast('Failed to load fields', 'error');
    }
}

async function toggleFieldPII(entityName, fieldName, markAsPII) {
    if (markAsPII) {
        // Show professional modal for marking as PII
        showMarkAsPIIModal(entityName, fieldName);
    } else {
        // Show professional confirmation for removing PII
        showConfirmation(
            'Remove PII Marking',
            `Are you sure you want to remove PII marking from <strong>${entityName}.${fieldName}</strong>?<br><br>The field will revert to non-PII status.`,
            'Remove PII',
            'btn-danger',
            async () => {
                try {
                    const response = await fetch(`${API_BASE}/config/remove-pii`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            entityName,
                            fieldName,
                            changedBy: 'admin',
                            reason: 'Removed via UI'
                        })
                    });
                    const data = await response.json();

                    if (data.success) {
                        showToast(`Successfully removed PII marking from ${entityName}.${fieldName}`, 'success');
                        // Preserve entity selection and reload
                        await reloadEntityFieldsPreservingSelection(entityName);
                    } else {
                        showToast(data.error || 'Failed to remove PII marking', 'error');
                    }
                } catch (error) {
                    showToast('Request failed. Please try again.', 'error');
                }
            }
        );
    }
}

// Audit Logs
async function loadAuditLogs() {
    const container = document.getElementById('audit-logs');
    const filter = document.getElementById('audit-filter').value;

    try {
        const response = await fetch(`${API_BASE}/audit`);
        let audits = await response.json();

        if (filter) {
            audits = audits.filter(a => a.operation === filter);
        }

        if (audits.length === 0) {
            container.innerHTML = '<p class="loading">No audit logs found</p>';
            return;
        }

        const operationIcons = {
            'DATA_EXPORT': 'EXP',
            'DATA_ANONYMIZATION': 'ANO',
            'DATA_DELETION': 'DEL',
            'CONSENT_GRANTED': 'CON',
            'CONSENT_REVOKED': 'REV'
        };

        container.innerHTML = audits.reverse().map(audit => {
            // Display affected entities as badges
            const entitiesHTML = audit.affectedEntities && audit.affectedEntities.length > 0
                ? audit.affectedEntities.map(entity =>
                    `<span class="badge badge-entity">${entity}</span>`
                  ).join(' ')
                : `<span class="badge badge-entity">${audit.entityType || 'Unknown'}</span>`;

            const entityCount = audit.affectedEntities ? audit.affectedEntities.length : 1;
            const entityLabel = entityCount > 1 ? `${entityCount} entities` : '1 entity';

            return `
                <div class="audit-item">
                    <div class="audit-icon">${operationIcons[audit.operation] || 'LOG'}</div>
                    <div class="audit-content">
                        <h4>${audit.operation.replace(/_/g, ' ')}</h4>
                        <p>
                            User: <strong>${audit.subjectId}</strong> |
                            Affected: ${entitiesHTML}
                            <span class="entity-count">(${entityLabel})</span> |
                            By: ${audit.performedBy}
                        </p>
                        <p class="audit-meta">${formatTimestamp(audit.timestamp)} | Status: ${audit.success ? 'Success' : 'Failed'}</p>
                    </div>
                </div>
            `;
        }).join('');
    } catch (error) {
        container.innerHTML = '<p class="loading">Failed to load audit logs</p>';
    }
}

// Helper Functions
function showResults(content) {
    const resultsSection = document.getElementById('operation-results');
    const resultsContent = document.getElementById('results-content');
    resultsContent.textContent = content;
    resultsSection.style.display = 'block';
    resultsSection.scrollIntoView({ behavior: 'smooth' });
}

// NEW: Show export data in a modal with download option
function showExportModal(userId, data) {
    const jsonString = JSON.stringify(data, null, 2);
    const fileName = `gdpr-export-${userId}-${Date.now()}.json`;

    // Create modal HTML
    const modalHTML = `
        <div class="modal-overlay" id="export-modal">
            <div class="modal-content">
                <div class="modal-header">
                    <h2>Data Export - ${userId}</h2>
                    <button class="modal-close" onclick="closeExportModal()">&times;</button>
                </div>
                <div class="modal-body">
                    <div class="export-stats">
                        <div class="export-stat">
                            <strong>Export Date:</strong> ${new Date().toLocaleString()}
                        </div>
                        <div class="export-stat">
                            <strong>User ID:</strong> ${userId}
                        </div>
                        <div class="export-stat">
                            <strong>Data Size:</strong> ${(jsonString.length / 1024).toFixed(2)} KB
                        </div>
                    </div>
                    <div class="export-data">
                        <pre id="export-json-content">${jsonString}</pre>
                    </div>
                </div>
                <div class="modal-footer">
                    <button class="btn btn-success" onclick="downloadExportData('${fileName}')">
                        Download JSON
                    </button>
                    <button class="btn btn-primary" onclick="copyExportData()">
                        Copy to Clipboard
                    </button>
                    <button class="btn btn-secondary" onclick="closeExportModal()">
                        Close
                    </button>
                </div>
            </div>
        </div>
    `;

    // Add modal to page
    document.body.insertAdjacentHTML('beforeend', modalHTML);

    // Store data for download
    window.currentExportData = jsonString;
}

function closeExportModal() {
    const modal = document.getElementById('export-modal');
    if (modal) {
        modal.remove();
    }
    window.currentExportData = null;
}

function downloadExportData(fileName) {
    if (!window.currentExportData) {
        showToast('No export data available', 'error');
        return;
    }

    // Create blob and download
    const blob = new Blob([window.currentExportData], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);

    showToast('Export downloaded successfully', 'success');
}

function copyExportData() {
    if (!window.currentExportData) {
        showToast('No export data available', 'error');
        return;
    }

    // Copy to clipboard
    navigator.clipboard.writeText(window.currentExportData)
        .then(() => {
            showToast('Copied to clipboard!', 'success');
        })
        .catch(err => {
            // Fallback for older browsers
            const textArea = document.createElement('textarea');
            textArea.value = window.currentExportData;
            document.body.appendChild(textArea);
            textArea.select();
            document.execCommand('copy');
            document.body.removeChild(textArea);
            showToast('Copied to clipboard!', 'success');
        });
}

function showToast(message, type = 'info') {
    const toast = document.getElementById('toast');
    toast.textContent = message;
    toast.className = `toast ${type} show`;

    setTimeout(() => {
        toast.classList.remove('show');
    }, 3000);
}

function formatTimestamp(timestamp) {
    if (!timestamp) return 'N/A';
    const date = new Date(timestamp);
    return date.toLocaleString();
}

function refreshData() {
    const activePage = document.querySelector('.page.active').id.replace('-page', '');
    navigateToPage(activePage);
    showToast('Data refreshed', 'info');
}

// Auto-refresh dashboard stats every 30 seconds
setInterval(() => {
    const activePage = document.querySelector('.page.active').id;
    if (activePage === 'dashboard-page') {
        loadDashboard();
    }
}, 30000);

// ============================================
// Professional Modal Dialog Functions
// ============================================

// Global variables for modal state
let currentModalAction = null;
let currentModalData = {};

// Open modal
function openModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) {
        modal.classList.add('show');
        document.body.style.overflow = 'hidden'; // Prevent background scroll
    }
}

// Close modal
function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) {
        modal.classList.remove('show');
        document.body.style.overflow = ''; // Restore scroll
        currentModalAction = null;
        currentModalData = {};
    }
}

// Close modal when clicking outside
document.addEventListener('click', function(e) {
    if (e.target.classList.contains('modal')) {
        closeModal(e.target.id);
    }
});

// Close modal on Escape key
document.addEventListener('keydown', function(e) {
    if (e.key === 'Escape') {
        const openModal = document.querySelector('.modal.show');
        if (openModal) {
            closeModal(openModal.id);
        }
    }
});

// Toggle anonymization value field based on anonymizable checkbox
document.getElementById('modal-anonymizable').addEventListener('change', function() {
    const valueGroup = document.getElementById('anonymization-value-group');
    if (this.checked) {
        valueGroup.style.display = 'block';
    } else {
        valueGroup.style.display = 'none';
        document.getElementById('modal-anonymization-value').value = '';
    }
});

// Show confirmation modal
function showConfirmation(title, message, btnText, btnClass, onConfirm) {
    document.getElementById('confirm-title').textContent = title;
    document.getElementById('confirm-message').innerHTML = message;

    const confirmBtn = document.getElementById('confirm-btn');
    confirmBtn.textContent = btnText;
    confirmBtn.className = `btn ${btnClass}`;

    currentModalAction = onConfirm;
    openModal('confirmation-modal');
}

// Confirm action handler
function confirmAction() {
    if (typeof currentModalAction === 'function') {
        currentModalAction();
    }
    closeModal('confirmation-modal');
}

// Mark as PII - Show configuration modal
function showMarkAsPIIModal(entityName, fieldName) {
    currentModalData = { entityName, fieldName };

    // Update modal title
    document.getElementById('modal-field-name').textContent = `${entityName}.${fieldName}`;

    // Reset form
    document.getElementById('modal-data-category').value = 'BEHAVIORAL';
    document.getElementById('modal-exportable').checked = true;
    document.getElementById('modal-anonymizable').checked = true;
    document.getElementById('modal-anonymization-value').value = '';
    document.getElementById('modal-description').value = '';
    document.getElementById('anonymization-value-group').style.display = 'block';

    openModal('pii-config-modal');
}

// Confirm mark as PII
async function confirmMarkAsPII() {
    const { entityName, fieldName } = currentModalData;

    const dataCategory = document.getElementById('modal-data-category').value;
    const exportable = document.getElementById('modal-exportable').checked;
    const anonymizable = document.getElementById('modal-anonymizable').checked;
    const anonymizationValue = document.getElementById('modal-anonymization-value').value.trim() || null;
    const description = document.getElementById('modal-description').value.trim() || null;

    closeModal('pii-config-modal');

    try {
        const response = await fetch(`${API_BASE}/config/mark-as-pii`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                entityName,
                fieldName,
                dataCategory,
                exportable,
                anonymizable,
                anonymizationValue,
                description,
                changedBy: 'admin',
                reason: 'Configured via UI'
            })
        });
        const data = await response.json();

        if (data.success) {
            showToast(`Successfully marked ${entityName}.${fieldName} as PII`, 'success');
            // Preserve entity selection and reload
            await reloadEntityFieldsPreservingSelection(entityName);
        } else {
            showToast(data.error || 'Failed to mark as PII', 'error');
        }
    } catch (error) {
        showToast('Request failed. Please try again.', 'error');
    }
}

// Helper function to reload entity fields while preserving the entity selection
async function reloadEntityFieldsPreservingSelection(entityName) {
    // Set the dropdown value to the entity
    const selector = document.getElementById('entity-selector');
    selector.value = entityName;

    // Reload the fields for this entity
    await loadEntityFields();
}
