(function () {
    const search = document.getElementById('vacancySearch');
    if (!search) return;
    const rows = Array.from(document.querySelectorAll('#vacancyList tbody tr:not(#vacancyNoResults)'),
        row => ({
            row,
            text: Array.from(row.querySelectorAll('.vacancy-designation, .vacancy-project'),
                cell => cell.textContent.trim()).join(' ').toLowerCase()
        }));
    function filterVacancies() {
        const query = search.value.trim().toLowerCase();
        let matches = 0;
        rows.forEach(({row, text}) => {
            row.hidden = !text.includes(query);
            if (!row.hidden) row.cells[0].textContent = ++matches;
        });
        document.getElementById('vacancyMatches').textContent = matches + ' of ' + rows.length;
        document.getElementById('vacancyNoResults').hidden = matches > 0;
    }
    search.addEventListener('input', filterVacancies);
    filterVacancies();
})();
