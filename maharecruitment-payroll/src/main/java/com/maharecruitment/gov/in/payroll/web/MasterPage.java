package com.maharecruitment.gov.in.payroll.web;

import java.util.List;

/** View model for the one generic master screen (payroll/master.html). */
public record MasterPage(
        String title,
        String subtitle,
        String basePath,
        String activeTab,
        List<String> columns,
        List<Row> rows,
        List<Field> fields,
        String editId,
        boolean canManage,
        boolean canCreate,
        boolean canToggle,
        String formHint,
        List<Filter> filters) {

    public MasterPage(String title, String subtitle, String basePath, String activeTab, List<String> columns,
            List<Row> rows, List<Field> fields, String editId, boolean canManage, boolean canCreate,
            boolean canToggle, String formHint) {
        this(title, subtitle, basePath, activeTab, columns, rows, fields, editId, canManage, canCreate, canToggle,
                formHint, List.of());
    }

    public record Row(String id, List<String> cells, boolean active, boolean editable, String extraLinkLabel, String extraLinkUrl) {
    }

    /** A list filter dropdown: request parameter name, label, choices and the chosen value (null = all). */
    public record Filter(String name, String label, List<Option> options, String value) {
    }

    public record Option(String value, String label) {
    }

    /** type: text, number, date, select, checkbox, textarea. */
    public record Field(String name, String label, String type, String value, boolean required, boolean readOnly,
            String hint, List<Option> options) {

        public static Field text(String name, String label, String value, boolean required, String hint) {
            return new Field(name, label, "text", value, required, false, hint, List.of());
        }

        public static Field readOnlyText(String name, String label, String value, String hint) {
            return new Field(name, label, "text", value, false, true, hint, List.of());
        }

        public static Field number(String name, String label, String value, boolean required, String hint) {
            return new Field(name, label, "number", value, required, false, hint, List.of());
        }

        public static Field date(String name, String label, String value, boolean required, String hint) {
            return new Field(name, label, "date", value, required, false, hint, List.of());
        }

        public static Field textarea(String name, String label, String value, String hint) {
            return new Field(name, label, "textarea", value, false, false, hint, List.of());
        }

        public static Field checkbox(String name, String label, boolean checked, String hint) {
            return new Field(name, label, "checkbox", checked ? "true" : "false", false, false, hint, List.of());
        }

        /** Several values under one name (type "multiselect"); only meaningful when adding new records. */
        public static Field multiselect(String name, String label, String hint, List<Option> options) {
            return new Field(name, label, "multiselect", "", true, false, hint, options);
        }

        public static Field select(String name, String label, String value, boolean required, String hint,
                List<Option> options) {
            return new Field(name, label, "select", value, required, false, hint, options);
        }
    }
}
