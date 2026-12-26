package jp.nestaida.gsiworld.layer;
public record LayerValidationIssue(Severity severity, String code, String message) {
    public enum Severity { ERROR, WARNING }
}
