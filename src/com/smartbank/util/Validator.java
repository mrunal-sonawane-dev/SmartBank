package com.smartbank.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/** Input validation rules (Module 2 - Validate Input Data). */
public class Validator {

    public static final DateTimeFormatter DOB_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final Pattern NAME   = Pattern.compile("^[A-Za-z][A-Za-z .]{1,59}$");
    private static final Pattern MOBILE = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern EMAIL  = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern AADHAAR = Pattern.compile("^[0-9]{12}$");
    private static final Pattern PAN    = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");
    private static final Pattern PIN    = Pattern.compile("^[0-9]{4}$");

    public static boolean isName(String s)    { return NAME.matcher(s).matches(); }
    public static boolean isMobile(String s)  { return MOBILE.matcher(s).matches(); }
    public static boolean isEmail(String s)   { return s.length() <= 100 && EMAIL.matcher(s).matches(); }
    public static boolean isAadhaar(String s) { return AADHAAR.matcher(s).matches(); }
    public static boolean isPan(String s)     { return PAN.matcher(s.toUpperCase()).matches(); }
    public static boolean isPin(String s)     { return PIN.matcher(s).matches(); }
    public static boolean isAddress(String s) { return s.length() >= 5 && s.length() <= 200; }

    /** dd-MM-yyyy, a real date, and the person must be at least 18. */
    public static boolean isAdultDob(String s) {
        try {
            LocalDate d = LocalDate.parse(s, DOB_FORMAT);
            return !d.isAfter(LocalDate.now().minusYears(18)) && d.isAfter(LocalDate.now().minusYears(110));
        } catch (Exception e) {
            return false;
        }
    }
}
