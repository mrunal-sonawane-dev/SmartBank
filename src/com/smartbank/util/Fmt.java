package com.smartbank.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;

public class Fmt {

    public static String money(BigDecimal b) {
        return "Rs. " + new DecimalFormat("#,##0.00").format(b);
    }

    public static String txnId(long id) {
        return "TXN" + id;
    }
}
