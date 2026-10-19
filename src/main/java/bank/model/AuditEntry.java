package bank.model;

import java.time.LocalDateTime;

/** One line in the audit trail: who did what, and when. */
public record AuditEntry(LocalDateTime time, String user, String action) {
}
