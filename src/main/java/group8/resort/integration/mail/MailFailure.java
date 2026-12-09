package group8.resort.integration.mail;

public class MailFailure extends RuntimeException {
    private final boolean definite;

    public MailFailure(boolean definite) {
        super(definite ? "SMTP rejected dispatch." : "SMTP outcome unknown. Review required.");
        this.definite = definite;
    }

    public boolean definite() { return definite; }
}
