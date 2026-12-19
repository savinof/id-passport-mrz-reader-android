package it.links.scanmrz;

/** Fixed-width TD1/TD3 fields. Checks detect transcription errors, not authenticity. */
public final class MrzFields {
    public final String number;
    public final String birth;
    public final String expiry;

    private MrzFields(String number, String birth, String expiry) {
        this.number = number;
        this.birth = birth;
        this.expiry = expiry;
    }

    /** Returns null when the scanner should try another frame. */
    public static MrzFields read(String raw, boolean passport) {
        if (raw == null) return null;
        String s = raw.replaceAll("\\s", "");
        if (s.length() != (passport ? 88 : 90) || !s.matches("[A-Z0-9<]+")) return null;
        if (passport ? s.charAt(0) != 'P' : "IAC".indexOf(s.charAt(0)) < 0) return null;

        int id = passport ? 44 : 5;
        int dob = passport ? 57 : 30;
        int exp = passport ? 65 : 38;
        String number = s.substring(id, id + 9);
        String birth = s.substring(dob, dob + 6);
        String expiry = s.substring(exp, exp + 6);
        if (!birth.matches("[0-9]{6}") || !expiry.matches("[0-9]{6}")
                || number.equals("<<<<<<<<<") || !matches(number, s.charAt(id + 9))
                || !matches(birth, s.charAt(dob + 6)) || !matches(expiry, s.charAt(exp + 6))) {
            return null;
        }
        if (passport) {
            String optional = s.substring(72, 86);
            if (!(optional.equals("<<<<<<<<<<<<<<") && s.charAt(86) == '<')
                    && !matches(optional, s.charAt(86))) return null;
        }
        String composite = passport
                ? s.substring(44, 54) + s.substring(57, 64) + s.substring(65, 87)
                : s.substring(5, 30) + s.substring(30, 37) + s.substring(38, 45) + s.substring(48, 59);
        if (!matches(composite, s.charAt(passport ? 87 : 59))) return null;
        return new MrzFields(number, birth, expiry);
    }

    private static boolean matches(String field, char expected) {
        int[] weights = {7, 3, 1};
        int total = 0;
        for (int i = 0; i < field.length(); i++) {
            char c = field.charAt(i);
            total += (c == '<' ? 0 : Character.digit(c, 36)) * weights[i % 3];
        }
        return expected == '0' + total % 10;
    }
}
