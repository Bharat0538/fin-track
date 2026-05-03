package com.fintrack.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

public class CurrencyUtil {

    public static String formatCurrency(BigDecimal amount, String currencyCode, Locale locale) {
        if (amount == null)
            return null;
        NumberFormat currencyFormatter = NumberFormat.getCurrencyInstance(locale != null ? locale : Locale.US);
        if (currencyCode != null && !currencyCode.isBlank()) {
            try {
                currencyFormatter.setCurrency(Currency.getInstance(currencyCode));
            } catch (IllegalArgumentException e) {
                // ignore and use default
            }
        }
        return currencyFormatter.format(amount);
    }

    public static String formatCurrency(BigDecimal amount, String currencyCode) {
        return formatCurrency(amount, currencyCode, Locale.US);
    }

    public static BigDecimal roundAmount(BigDecimal amount) {
        if (amount == null)
            return null;
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
