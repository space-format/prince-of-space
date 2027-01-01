package com.example.showcase;

class Scenario {
    // Scenario 54: Nested wrapped calls — inner ')' must stack continuation indent (not flush with outer call)
    public void nestedWrappedCallInnerListContinuationScenario54(String issueKey) {
        auditLogSuccessWithMessageScenario54(
                i18nGetTextScenario54(
                        UpdateALItemsConversationExecutionStatusScenario54.SUCCESS.getI18nKeyScenario54(),
                        resultGetNameScenario54(),
                        issueKey
                ),
                ""
        );
    }
}
