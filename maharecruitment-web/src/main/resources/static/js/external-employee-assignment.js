(() => {
    const department = document.getElementById("departmentId");
    const sub = document.getElementById("subDepartmentId");
    const project = document.getElementById("employeeProjectId");
    const status = document.getElementById("projectAvailability");
    if (!project) return;
    const enhance = window.jQuery?.fn?.select2;
    function makeSearchable(field) {
        window.jQuery(field).select2({
            theme: "bootstrap-5",
            width: "100%",
            dropdownCssClass: "assignment-project-menu"
        }).on("select2:open", () => {
            const input = document.querySelector(".assignment-project-menu .select2-search__field");
            if (input) {
                input.placeholder = "Search " + field.labels[0].textContent.replace("*", "").trim().toLowerCase();
                input.setAttribute("aria-label", input.placeholder);
                input.focus();
            }
        });
    }
    if (!department || !sub) {
        if (enhance) makeSearchable(project);
        return;
    }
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
        if (enhance) window.jQuery([sub, project]).trigger("change.select2");
        status.textContent = !department.value ? "Choose a department to see projects."
            : matches.length ? "" : "No active external projects match. Try another department or sub-department.";
    }

    function changeDepartment() {
        sub.value = "";
        project.value = "";
        refresh();
    }
    refresh();
    if (enhance) {
        [department, sub, project].forEach(makeSearchable);
        window.jQuery(department).on("change", changeDepartment);
        window.jQuery(sub).on("change", refresh);
    } else {
        department.addEventListener("change", changeDepartment);
        sub.addEventListener("change", refresh);
    }
})();
