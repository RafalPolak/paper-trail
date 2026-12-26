package io.papertrail.workflow;

/** Messages that processes wait for. The build fails if this list and the BPMN files differ. */
public enum ProcessMessage {
    PERMIT_APPLICATION_SUBMITTED("PermitApplicationSubmitted"),
    FEE_PAID("FeePaid"),
    APPLICATION_WITHDRAWN("ApplicationWithdrawn"),
    APPEAL_FILED("AppealFiled"),
    APPEAL_WITHDRAWN("AppealWithdrawn"),
    DOCUMENTS_RESUBMITTED("DocumentsResubmitted"),
    REMEDIATION_COMPLETED("RemediationCompleted"),
    RENEWAL_SCAN_REQUESTED("RenewalScanRequested");

    private final String nameInModel;

    ProcessMessage(String nameInModel) {
        this.nameInModel = nameInModel;
    }

    public String nameInModel() {
        return nameInModel;
    }
}
