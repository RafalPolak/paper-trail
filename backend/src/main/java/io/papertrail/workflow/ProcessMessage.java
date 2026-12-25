package io.papertrail.workflow;

/** Messages that processes wait for. The build fails if this list and the BPMN files differ. */
public enum ProcessMessage {
    PERMIT_APPLICATION_SUBMITTED("PermitApplicationSubmitted"),
    DOCUMENTS_RESUBMITTED("DocumentsResubmitted"),
    REMEDIATION_COMPLETED("RemediationCompleted");

    private final String nameInModel;

    ProcessMessage(String nameInModel) {
        this.nameInModel = nameInModel;
    }

    public String nameInModel() {
        return nameInModel;
    }
}
