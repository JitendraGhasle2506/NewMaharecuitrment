(() => {
    const department = document.getElementById("departmentId");
    const sub = document.getElementById("subDepartmentId");
    const project = document.getElementById("employeeProjectId");
    const status = document.getElementById("projectAvailability");
    const subs = Array.from(sub.options).slice(1);
    const projects = Array.from(project.options).slice(1);

    function refresh() {
        const selectedSub = sub.value;
        const selectedProject = project.value;
        const matchingSubs = subs.filter(option => option.dataset.department === department.value);
        sub.replaceChildren(sub.options[0], ...matchingSubs);
        sub.value = matchingSubs.some(option => option.value === selectedSub) ? selectedSub : "";
        sub.disabled = !matchingSubs.length;

        const matches = projects.filter(option => department.value && (option.dataset.sub
            ? option.dataset.sub === sub.value
            : option.dataset.department === department.value));
        project.replaceChildren(project.options[0], ...matches);
        project.value = matches.some(option => option.value === selectedProject) ? selectedProject : "";
        status.textContent = !department.value ? "Choose a department to see projects."
            : matches.length ? "" : "No active external projects match. Try another department or sub-department.";
    }

    department.addEventListener("change", () => {
        sub.value = "";
        project.value = "";
        refresh();
    });
    sub.addEventListener("change", refresh);
    refresh();
})();
