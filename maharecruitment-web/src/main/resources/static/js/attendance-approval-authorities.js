(() => {
    const levels = document.getElementById('approval-levels');
    const addButton = document.getElementById('add-approval-level');
    const maxLevels = Number(addButton.dataset.maxLevels);
    const template = levels.querySelector('.approval-row').cloneNode(true);

    const searchable = window.jQuery && window.jQuery.fn.select2;

    function enhance(row) {
        if (searchable) {
            window.jQuery(row.querySelector('select')).select2({theme: 'bootstrap-5', width: '100%', placeholder: 'Select an approver'});
        }
    }

    function focusRow(row) {
        const box = row.querySelector('.select2-selection');
        (box || row.querySelector('select')).focus();
    }

    function updateLevels() {
        const rows = Array.from(levels.querySelectorAll('.approval-row'));
        addButton.disabled = rows.length >= maxLevels;
        rows.forEach((row, index) => {
            const level = rows.length - index;
            const position = index === 0 ? ' · Approves first' : (level === 1 ? ' · Final approval' : '');
            row.querySelector('.approval-level-label').textContent = 'Level ' + level + position;
            row.querySelector('[data-move="up"]').disabled = index === 0;
            row.querySelector('[data-move="down"]').disabled = index === rows.length - 1;
            row.querySelector('[data-remove]').disabled = rows.length === 1;
        });
    }

    addButton.addEventListener('click', () => {
        if (levels.children.length >= maxLevels) {
            return;
        }
        const row = template.cloneNode(true);
        row.querySelector('select').value = '';
        levels.append(row);
        enhance(row);
        updateLevels();
        focusRow(row);
    });

    levels.addEventListener('click', (event) => {
        const button = event.target.closest('button');
        if (!button || button.disabled) {
            return;
        }
        const rows = Array.from(levels.querySelectorAll('.approval-row'));
        const row = button.closest('.approval-row');
        const index = rows.indexOf(row);
        if (button.hasAttribute('data-remove')) {
            row.remove();
            focusRow(rows[index + 1] || rows[index - 1]);
        } else if (button.dataset.move === 'up') {
            rows[index - 1].before(row);
        } else if (button.dataset.move === 'down') {
            rows[index + 1].after(row);
        }
        updateLevels();
    });

    levels.querySelectorAll('.approval-row').forEach(enhance);
    updateLevels();
})();
