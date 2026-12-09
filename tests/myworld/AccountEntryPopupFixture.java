package orsc;

import orsc.graphics.two.MudClientGraphics;

public final class AccountEntryPopupFixture {
    public static void main(String[] args) {
        for (int scale : new int[]{1, 2}) {
            checkRegistration(scale);
        }
        String punctuation = "Secret!,`\\%";
        require(AccountPassword.valid(punctuation, 4, true), "symbols accepted on supported servers");
        require(!AccountPassword.valid(punctuation, 4, false), "legacy signup still avoids symbol substitution");
        require(AccountPassword.padded(punctuation, true).trim().equals(punctuation), "exact wire field");
        require(AccountPassword.padded(punctuation, false).trim().equals("Secret_____"), "legacy wire field");
        require(AccountPassword.padded("old password", true).trim().equals("old_password"), "old space alias retained");
        require(!AccountPassword.valid("new password", 4, true), "new passwords exclude spaces");
        System.out.println("PASS signup symbols and blocking pairing receipt at both login scales");
    }

    private static void checkRegistration(int scale) {
        int x = 400 * scale;
        int y = 270 * scale;
        MudClientGraphics surface = new MudClientGraphics(2 * x, 2 * y, 1);
        AccountEntryPreview entry = new AccountEntryPreview(surface, x, y, scale, true);
        entry.startRegistration();
        String password = "S`cret!,\\_";
        type(entry, "fixtureuser\t" + password + "\t" + password);
        require(entry.password().equals(password) && entry.repeatPassword().equals(password), "password fields preserve symbols");
        require(entry.updateRegistration(x - 72 * scale, y + 135 * scale, 0, 1, false, true, false)
            == AccountEntryPreview.RegistrationAction.CREATE, "symbols can be submitted");

        for (String code : new String[]{"F7K9", "abcde23456fghjk7"}) {
            checkPairingReceipt(entry, x, y, scale, code);
        }
    }

    private static void checkPairingReceipt(AccountEntryPreview entry, int x, int y, int scale, String code) {
        require(AccountEntryPreview.validPairingReceiptCode(code), "supported pairing code displays a receipt");
        entry.showPairingReceipt(code);
        require(entry.password().isEmpty() && entry.repeatPassword().isEmpty(), "completed signup clears password fields");
        entry.keyPressed(1, 27, 27);
        require(entry.updateRegistration(x + 72 * scale, y + 135 * scale, 0, 1, true, true, true)
            == AccountEntryPreview.RegistrationAction.NONE, "Escape, Enter, and the underlying Cancel cannot dismiss the modal");
        require(entry.pendingPairingCode().equals(code), "pairing code stays available until acknowledged");
        require(entry.updateRegistration(x, y + 62 * scale, 0, 1, false, true, true)
            == AccountEntryPreview.RegistrationAction.ACKNOWLEDGE, "OK acknowledges the receipt");
        entry.startRegistration();
        require(entry.pendingPairingCode().isEmpty(), "acknowledged code is cleared");
    }

    private static void type(AccountEntryPreview entry, String text) {
        for (int index = 0; index < text.length(); index++) entry.keyPressed(1, text.charAt(index), 0);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
