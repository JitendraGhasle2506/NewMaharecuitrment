(() => {
    const modalEl = document.getElementById('assetHistoryModal');
    if (!modalEl) return;
    const $ = (id) => document.getElementById(id);
    const baseUrl = modalEl.dataset.historyBase;

    const show = (id) => ['assetHistoryLoading', 'assetHistoryError', 'assetHistoryContent']
        .forEach((x) => $(x).classList.toggle('d-none', x !== id));

    const fmtDate = (v) => {
        const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(v || '');
        return m ? m[3] + '-' + m[2] + '-' + m[1] : (v || '-');
    };

    const pill = (status) => {
        const el = document.createElement('span');
        const key = status === 'PENDING_RETURN' ? 'pending' : (status || '').toLowerCase();
        el.className = 'ah-pill ' + key;
        el.textContent = status === 'PENDING_RETURN' ? 'Pending return'
            : status ? status.charAt(0) + status.slice(1).toLowerCase() : '-';
        return el;
    };

    // columns: [key, label, kind]; kind: date | status | wide | text
    const fill = (tbodyId, rows, columns, emptyText) => {
        const body = $(tbodyId);
        body.textContent = '';
        if (!rows.length) {
            const tr = document.createElement('tr');
            const td = document.createElement('td');
            td.colSpan = columns.length;
            td.className = 'text-muted text-center py-4';
            td.textContent = emptyText;
            tr.appendChild(td);
            body.appendChild(tr);
            return;
        }
        rows.forEach((row) => {
            const tr = document.createElement('tr');
            columns.forEach(([key, label, kind], i) => {
                const td = document.createElement('td');
                if (i === 0 || kind === 'wide') td.classList.add('ah-wide');
                const lab = document.createElement('span');
                lab.className = 'ah-label';
                lab.textContent = label;
                td.appendChild(lab);
                if (kind === 'status') {
                    td.appendChild(pill(row[key]));
                } else {
                    const v = document.createElement('span');
                    v.textContent = kind === 'date' ? fmtDate(row[key]) : (row[key] || '-');
                    if (i === 0) v.className = 'fw-semibold';
                    td.appendChild(v);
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
                $('assetHistoryCurrentStat').textContent = data.current.length;
                $('assetHistoryReleasedStat').textContent = data.released.length;
                fill('assetHistoryCurrent', data.current,
                    [['code', 'Asset code'], ['name', 'Asset'], ['category', 'Category'], ['assignedOn', 'Assigned on', 'date'], ['status', 'Status', 'status']],
                    'No assets are currently with this employee.');
                fill('assetHistoryReleased', data.released,
                    [['code', 'Asset code'], ['name', 'Asset'], ['category', 'Category'], ['assignedOn', 'Assigned on', 'date'],
                     ['returnedOn', 'Released on', 'date'], ['status', 'Status', 'status'], ['remarks', 'Remarks', 'wide']],
                    'No assets have been released or returned yet.');
                show('assetHistoryContent');
            })
            .catch(() => show('assetHistoryError'));
    });
})();
