(function () {
    "use strict";

    document.addEventListener("DOMContentLoaded", function () {
        const form = document.getElementById("employeeProjectBulkMappingForm");
        const projectPicker = document.getElementById("bulkEmployeeProjectPicker");
        const bulkProjectId = document.getElementById("employeeProjectBulkProjectId");
        const selectAll = document.getElementById("employeeProjectSelectAll");
        const selectCompatible = document.getElementById("employeeProjectSelectCompatible");
        const clearSelection = document.getElementById("employeeProjectClearSelection");
        const selectedCount = document.getElementById("employeeProjectSelectedCount");
        const scopeHint = document.getElementById("employeeProjectScopeHint");

        if (!projectPicker) return;
        const picker = window.jQuery?.fn?.select2 ? window.jQuery(projectPicker) : null;
        if (picker) {
            picker.select2({
                theme: "bootstrap-5",
                width: "100%",
                minimumResultsForSearch: 0,
                matcher: function (params, option) {
                    const term = (params.term || "").trim().toLowerCase();
                    const code = option.element?.dataset.code || "";
                    return option.text.toLowerCase().includes(term) || code.toLowerCase().includes(term)
                        ? option : null;
                },
                dropdownCssClass: "assignment-project-menu",
                language: { noResults: () => "No projects match this name or code." }
            }).on("change", changeProject).on("select2:open", function () {
                const search = document.querySelector(".assignment-project-menu .select2-search__field");
                if (search) {
                    search.placeholder = "Search by project name or code";
                    search.setAttribute("aria-label", search.placeholder);
                    search.focus();
                }
            });
        } else {
            projectPicker.addEventListener("change", changeProject);
        }

        const type = document.getElementById("employeeProjectType");
        type.addEventListener("change", function () {
            projectPicker.value = "";
            if (picker) picker.trigger("change.select2");
            projectPicker.form.requestSubmit();
        });
        projectPicker.form.addEventListener("formdata", function (event) {
            if (!projectPicker.value) event.formData.delete("projectId");
        });

        if (!form) {
            return;
        }

        const rows = Array.from(form.querySelectorAll(".employee-project-row-check"));
        const target = document.getElementById("employeeProjectTarget");
        const assign = form.querySelector('button[type="submit"]');
        function selectedProject() {
            const option = projectPicker.options[projectPicker.selectedIndex];
            if (!option || !option.value) {
                return null;
            }
            return {
                scope: option.dataset.scope || "",
                departmentId: option.dataset.departmentId || "",
                subDepartmentId: option.dataset.subDepartmentId || ""
            };
        }

        function isCompatible(row, project) {
            if (!row || !project || !project.scope) {
                return false;
            }
            if (row.dataset.employeeScope !== project.scope) {
                return false;
            }
            if (project.subDepartmentId) {
                return row.dataset.employeeSubDepartmentId === project.subDepartmentId;
            }
            return Boolean(project.departmentId)
                && row.dataset.employeeDepartmentId === project.departmentId;
        }

        function compatibleChecks() {
            const project = selectedProject();
            return rows.filter(function (checkbox) {
                const row = checkbox.closest(".employee-project-row");
                return isCompatible(row, project);
            });
        }

        function updateSelectionState() {
            const compatible = compatibleChecks();
            const selected = rows.filter(function (checkbox) { return checkbox.checked; });
            if (assign) assign.disabled = selected.length === 0;
            if (selectCompatible) selectCompatible.disabled = compatible.length === 0;
            if (clearSelection) clearSelection.disabled = selected.length === 0;
            if (selectedCount) {
                selectedCount.textContent = selected.length + " selected";
            }
            if (selectAll) {
                selectAll.disabled = compatible.length === 0;
                selectAll.checked = compatible.length > 0 && selected.length === compatible.length;
                selectAll.indeterminate = selected.length > 0 && selected.length < compatible.length;
            }
        }

        function applyScope() {
            const project = selectedProject();
            if (target) target.textContent = project
                ? projectPicker.options[projectPicker.selectedIndex].text.trim()
                : "Select a project for bulk assignment";
            if (bulkProjectId) {
                bulkProjectId.value = projectPicker.value || "";
            }
            rows.forEach(function (checkbox) {
                const row = checkbox.closest(".employee-project-row");
                const compatible = isCompatible(row, project);
                checkbox.disabled = !compatible;
                if (!compatible) {
                    checkbox.checked = false;
                }
                if (row) {
                    row.classList.toggle("is-incompatible", Boolean(project) && !compatible);
                }
            });
            if (scopeHint) {
                scopeHint.textContent = project
                    ? "Only unassigned employees appear here. Open Mapped Employees to see current assignments."
                    : "Select a project to enable compatible employees.";
            }
            updateSelectionState();
        }

        rows.forEach(function (checkbox) {
            checkbox.addEventListener("change", updateSelectionState);
        });
        function changeProject() {
            if (form) {
                rows.forEach(function (checkbox) { checkbox.checked = false; });
                applyScope();
            }
            projectPicker.form.requestSubmit();
        }

        if (selectAll) {
            selectAll.addEventListener("change", function () {
                compatibleChecks().forEach(function (checkbox) {
                    checkbox.checked = selectAll.checked;
                });
                updateSelectionState();
            });
        }
        if (selectCompatible) {
            selectCompatible.addEventListener("click", function () {
                compatibleChecks().forEach(function (checkbox) { checkbox.checked = true; });
                updateSelectionState();
            });
        }
        if (clearSelection) {
            clearSelection.addEventListener("click", function () {
                rows.forEach(function (checkbox) { checkbox.checked = false; });
                updateSelectionState();
            });
        }

        form.addEventListener("submit", function (event) {
            if (!projectPicker.value || rows.every(function (checkbox) { return !checkbox.checked; })) {
                event.preventDefault();
                if (!projectPicker.value) {
                    scopeHint.textContent = "Select a project before assigning employees.";
                    projectPicker.focus();
                } else {
                    scopeHint.textContent = "Select at least one compatible employee.";
                }
            }
        });

        applyScope();
    });
})();
