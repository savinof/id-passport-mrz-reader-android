package it.links.scanmrz;

import org.junit.Test;
import static org.junit.Assert.*;

public class MrzFieldsTest {
    private static final String TD1 = "I<UTOD231458907<<<<<<<<<<<<<<<\n"
            + "7408122F1204159UTO<<<<<<<<<<<6\nERIKSSON<<ANNA<MARIA<<<<<<<<<<";
    private static final String TD3 = "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<\n"
            + "L898902C36UTO7408122F1204159ZE184226B<<<<<10";

    @Test public void extractsCard() {
        MrzFields result = MrzFields.read(TD1, false);
        assertEquals("D23145890", result.number);
        assertEquals("740812", result.birth);
    }

    @Test public void extractsPassportWithWhitespace() {
        MrzFields result = MrzFields.read(" " + TD3 + "\r\n", true);
        assertEquals("L898902C3", result.number);
        assertEquals("120415", result.expiry);
    }

    @Test public void rejectsWrongFormatAndInvalidText() {
        assertNull(MrzFields.read(null, true));
        assertNull(MrzFields.read(TD3, false));
        assertNull(MrzFields.read(TD1.substring(1), false));
        assertNull(MrzFields.read(TD1.replace('K', '?'), false));
    }

    @Test public void rejectsCorruptedCheckDigits() {
        assertNull(MrzFields.read(TD3.replace("C36", "C35"), true));
        assertNull(MrzFields.read(TD3.substring(0, TD3.length() - 1) + "1", true));
        assertNull(MrzFields.read(TD1.replace("6\nE", "5\nE"), false));
    }
}
