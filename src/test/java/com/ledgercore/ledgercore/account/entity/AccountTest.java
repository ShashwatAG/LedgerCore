
package com.ledgercore.ledgercore.account.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountTest {

    @Test
    void newAccountShouldHaveZeroBalance() {
        Account account = new Account(101L, "INR");

        assertEquals(0, account.getCachedBalance());
    }

    @Test
    void creditShouldIncreaseBalance() {
        Account account = new Account(101L, "INR");

        account.credit(50000);

        assertEquals(50000, account.getCachedBalance());
    }

    @Test
    void debitShouldDecreaseBalance() {
        Account account = new Account(101L, "INR");
        account.credit(100000);

        account.debit(30000);

        assertEquals(70000, account.getCachedBalance());
    }

    @Test
    void creditShouldRejectZeroOrNegativeAmount() {
        Account account = new Account(101L, "INR");

        assertThrows(
                IllegalArgumentException.class,
                () -> account.credit(0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> account.credit(-100)
        );
    }

    @Test
    void debitShouldRejectZeroOrNegativeAmount() {
        Account account = new Account(101L, "INR");

        assertThrows(
                IllegalArgumentException.class,
                () -> account.debit(0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> account.debit(-100)
        );
    }

    @Test
    void debitShouldRejectInsufficientBalance() {
        Account account = new Account(101L, "INR");
        account.credit(10000);

        assertThrows(
                IllegalArgumentException.class,
                () -> account.debit(20000)
        );

        assertEquals(10000, account.getCachedBalance());
    }

    @Test
    void creditShouldDetectOverflow() {
        Account account = new Account(101L, "INR");
        account.credit(Long.MAX_VALUE);

        assertThrows(
                ArithmeticException.class,
                () -> account.credit(1)
        );
    }
}
