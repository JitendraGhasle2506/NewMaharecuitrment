(() => {
    const project = document.getElementById('projectId');
    if (!project) return;

    const picker = project.form;
    const loadButton = picker.querySelector('button[type="submit"]');
    const loadProject = () => {
        if (project.value) picker.requestSubmit();
    };

    if (window.jQuery?.fn?.select2) {
        window.jQuery(project).select2({
            theme: 'bootstrap-5',
            width: '100%',
            placeholder: 'Search by project name',
            minimumResultsForSearch: 0,
            language: { noResults: () => 'No matching projects found' }
        }).on('change', loadProject);
    } else {
        project.addEventListener('change', loadProject);
    }
    loadButton.hidden = true;
})();
