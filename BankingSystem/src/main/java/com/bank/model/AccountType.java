package com.bank.model;

public enum AccountType {
    SAVINGS("Savings Account", 0.04),       // 4% annual interest
    CURRENT("Current Account", 0.01),       // 1% annual interest
    FIXED_DEPOSIT("Fixed Deposit", 0.07);   // 7% annual interest

    private final String displayName;
    private final double annualInterestRate;

    AccountType(String displayName, double annualInterestRate) {
        this.displayName = displayName;
        this.annualInterestRate = annualInterestRate;
    }

    public String getDisplayName()       { return displayName; }
    public double getAnnualInterestRate(){ return annualInterestRate; }
}
