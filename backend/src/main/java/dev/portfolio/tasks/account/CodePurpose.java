package dev.portfolio.tasks.account;

/** What a one-time email code is for. A code only works for the purpose it was sent for. */
public enum CodePurpose {
    VERIFY_EMAIL,
    RESET_PASSWORD
}
