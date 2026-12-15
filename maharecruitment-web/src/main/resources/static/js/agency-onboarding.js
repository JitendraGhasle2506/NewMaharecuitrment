document.getElementById('resignModal').addEventListener('show.bs.modal', (event) => {
    const trigger = event.relatedTarget;
    if (!trigger?.dataset.resignUrl) {
        event.preventDefault();
        return;
    }

    document.getElementById('resignForm').action = trigger.dataset.resignUrl;
    document.getElementById('resignEmployeeName').textContent = trigger.dataset.employeeName || '';
    const date = document.getElementById('resignationDate');
    date.value = date.max;
});
