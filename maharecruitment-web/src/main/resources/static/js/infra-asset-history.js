(() => {
    const modalEl = document.getElementById('assetHistoryModal');
    if (!modalEl) return;
    const $ = (id) => document.getElementById(id);
    const baseUrl = document.body.dataset.historyBase || '/infra/utilities/assets/allocations/';

    const show = (id) => ['assetHistoryLoading', 'assetHistoryError', 'assetHistoryContent']
        .forEach((x) => $(x).classList.toggle('d-none', x !== id));

    const fill = (tbodyId, rows, columns, emptyText) => {
        const body = $(tbodyId);
        body.textContent = '';
        if (!rows.length) {
            const tr = document.createElement('tr');
            const td = document.createElement('td');
            td.colSpan = columns.length;
            td.className = 'text-muted text-center py-3';
            td.textContent = emptyText;
            tr.appendChild(td);
            body.appendChild(tr);
            return;
        }
        rows.forEach((row) => {
            const tr = document.createElement('tr');
            columns.forEach((key, i) => {
                const td = document.createElement('td');
                if (key === 'status') {
                    const badge = document.createElement('span');
                    const status = row.status;
                    badge.className = 'badge ' + (status === 'ASSIGNED' ? 'bg-success'
                        : status === 'PENDING_RETURN' ? 'bg-warning text-dark' : 'bg-secondary');
                    badge.textContent = status === 'PENDING_RETURN' ? 'Pending return' : status;
                    td.appendChild(badge);
                } else {
                    td.textContent = row[key] || '-';
                    if (i === 0) td.className = 'fw-semibold';
                }
                tr.appendChild(td);
            });
            body.appendChild(tr);
        });
    };

    document.addEventListener('click', (event) => {
        const trigger = event.target.closest('[data-asset-history]');
        if (!trigger) return;
        show('assetHistoryLoading');
        $('assetHistoryEmployee').textContent = '';
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
        fetch(baseUrl + trigger.dataset.allocationId + '/employee-history', { headers: { Accept: 'application/json' } })
            .then((r) => { if (!r.ok) throw new Error(); return r.json(); })
            .then((data) => {
                $('assetHistoryEmployee').textContent = data.employeeName + (data.employeeCode ? ' (' + data.employeeCode + ')' : '');
                $('assetHistoryCurrentCount').textContent = data.current.length;
                $('assetHistoryReleasedCount').textContent = data.released.length;
                fill('assetHistoryCurrent', data.current, ['code', 'name', 'category', 'assignedOn', 'status'],
                    'No assets are currently with this employee.');
                fill('assetHistoryReleased', data.released, ['code', 'name', 'category', 'assignedOn', 'returnedOn', 'status', 'remarks'],
                    'No assets have been released or returned yet.');
                show('assetHistoryContent');
            })
            .catch(() => show('assetHistoryError'));
    });
})();
