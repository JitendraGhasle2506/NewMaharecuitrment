(function () {
    const page = document.getElementById('leaveReportPage');
    if (!page) return;
    const inputs = Array.from(page.querySelectorAll('.agency-leave-select'));
    const search = document.getElementById('leaveEmployeeSearch');
    const type = document.getElementById('leaveEmployeeType');
    const all = document.getElementById('agencyLeaveSelectAll');
    const clear = document.getElementById('leaveClearSelection');
    const download = document.getElementById('agencyLeaveApprovalDownload');
    const form = document.getElementById('agencyLeaveApprovalForm');
    const agencyPicker = document.getElementById('leaveAgencyId');
    const loadedAgency = form.querySelector('input[name="agencyId"]');
    const agencyChanged = () => agencyPicker && agencyPicker.value !== loadedAgency?.value;
    const visible = () => inputs.filter(input => !input.closest('tr').classList.contains('d-none'));
    function refresh() {
        const shown = visible();
        const count = inputs.filter(input => input.checked).length;
        document.getElementById('leaveSelectedCount').textContent = count;
        document.getElementById('leaveVisibleCount').textContent = shown.length;
        document.getElementById('leaveEmptyRow').classList.toggle('d-none', shown.length !== 0);
        all.disabled = shown.length === 0;
        all.checked = shown.length > 0 && shown.every(input => input.checked);
        all.indeterminate = !all.checked && shown.some(input => input.checked);
        clear.disabled = count === 0;
        download.disabled = count === 0 || agencyChanged();
        download.title = agencyChanged() ? 'Load employees for the selected agency first.' : '';
    }
    function filter() {
        const query = search.value.trim().toLowerCase();
        inputs.forEach(input => {
            const row = input.closest('tr');
            const matches = (!type.value || row.dataset.employeeType === type.value)
                && (!query || row.textContent.toLowerCase().includes(query));
            row.classList.toggle('d-none', !matches);
        });
        refresh();
    }
    inputs.forEach(input => input.addEventListener('change', refresh));
    all.addEventListener('change', () => { visible().forEach(input => { input.checked = all.checked; }); refresh(); });
    document.getElementById('leaveSelectAgency')?.addEventListener('click', () => {
        inputs.forEach(input => { input.checked = true; }); refresh();
    });
    clear.addEventListener('click', () => { inputs.forEach(input => { input.checked = false; }); refresh(); });
    search.addEventListener('input', filter);
    type.addEventListener('change', filter);
    agencyPicker?.addEventListener('change', refresh);
    form.addEventListener('submit', event => { if (agencyChanged() || !inputs.some(input => input.checked)) event.preventDefault(); });
    filter();
})();
