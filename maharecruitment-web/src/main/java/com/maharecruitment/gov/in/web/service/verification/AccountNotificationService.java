package com.maharecruitment.gov.in.web.service.verification;

public interface AccountNotificationService {

    void sendDepartmentCredentials(
            String email,
            String mobileNo,
            String contactName,
            String username,
            String temporaryPassword);

    void sendEmployeeCredentials(
            String email,
            String mobileNo,
            String contactName,
            String username,
            String temporaryPassword);

    void sendAgencyCredentials(
            String email,
            String mobileNo,
            String contactName,
            String username,
            String temporaryPassword);

    void sendResignationNotification(String email, String role, String employeeName, String resignDate);

    void sendResignationDecisionNotification(String email, String role, String employeeName, String decision,
            String lastWorkingDate, String remarks);

    void sendPasswordResetCompleted(String email, String mobileNo, String name);
}
