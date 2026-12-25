package io.papertrail.workflow;

/** Signals reach every running process that listens. The build fails if this list and the BPMN files differ. */
public enum ProcessSignal {
    MORATORIUM_DECLARED("MoratoriumDeclared");

    private final String nameInModel;

    ProcessSignal(String nameInModel) {
        this.nameInModel = nameInModel;
    }

    public String nameInModel() {
        return nameInModel;
    }
}
