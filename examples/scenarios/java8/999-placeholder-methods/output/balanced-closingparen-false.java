package com.example.showcase;

class Scenario {
    // Placeholder methods
    private void validate(String locale) {
    }

    private List<String> getColumns() {
        return Arrays.asList("id", "name");
    }

    private String getTableName() {
        return "users";
    }

    private String buildWhereClause() {
        return "active = true";
    }

    private String getOrderColumn() {
        return "name";
    }

    private int getLimit() {
        return 100;
    }

    private void loadData() {
    }

    private Object processData() {
        return null;
    }

    private Object transformResult(Object r, Object o) {
        return r;
    }

    private Object getDefaultOptions() {
        return null;
    }

    private void saveResult(Object r) {
    }

    private void notifyListeners(Object r) {
    }

    private void logError(String msg, Throwable t) {
    }

    private void saveWithVeryLongMethodNameForAlignmentRegression(String a, String b, String c, String d) {
    }

    private void cappedLogNoCustomerData(java.util.function.Consumer<AuditLogger> consumer) {
    }

    interface AuditLogger {
        void warn(String message, Throwable throwable);
    }
}
