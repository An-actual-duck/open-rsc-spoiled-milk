package orsc;

import java.util.concurrent.atomic.AtomicBoolean;
import orsc.graphics.gui.Panel;
import orsc.graphics.two.MudClientGraphics;

/** Classic pre-login forms for the account entry preview. */
final class AccountEntryPreview {
	private static final String RECOVERY_RECEIPT = "If this account is linked to Discord, check your DMs for a recovery request.";

	enum RegistrationAction { NONE, CANCEL, CREATE, ACKNOWLEDGE }
	enum RecoveryAction { NONE, BACK, SEND }

	private final Panel registration;
	private final Panel confirmation;
	private final Panel pairingReceipt;
	private final Panel recovery;
	private final boolean passwordSymbols;
	private final String passwordRequirements;
	private final int username;
	private final int password;
	private final int repeatPassword;
	private final int discord;
	private final int registrationStatus;
	private final int registrationDetail;
	private final int create;
	private final int cancelRegistration;
	private final int continueWithoutDiscord;
	private final int returnToRegistration;
	private final int pairingInstructions;
	private final int pairingCommand;
	private final int pairingDmOption;
	private final int acknowledgePairing;
	private final int recoveryUsername;
	private final int recoveryStatus;
	private final int sendRecovery;
	private final int backToLogin;
	private final AtomicBoolean escape = new AtomicBoolean();
	private boolean confirming;
	private String pendingPairingCode = "";

	AccountEntryPreview(MudClientGraphics surface, int x, int y, int scale, boolean passwordSymbols) {
		this.passwordSymbols = passwordSymbols;
		passwordRequirements = passwordSymbols ? "Use 4 to 20 letters, numbers, or symbols."
			: "Use 4 to 20 letters, numbers, or underscores.";
		AccountEntryLayout form = new AccountEntryLayout(surface, 32, x, y, scale);
		registration = form.panel;
		form.label(0, -139, "Create Account", 5, true);
		form.label(0, -117, "Choose a username of 2 to 12 letters, numbers or spaces.", 1, true);
		username = form.field(0, -89, 420, 12, "Username", false);
		form.label(0, -58, passwordRequirements, 1, true);
		password = form.field(-107, -29, 206, 20, "Password", true);
		repeatPassword = form.field(107, -29, 206, 20, "Confirm password", true);
		discord = form.field(0, 19, 420, 32, "Discord Username (optional)", false);
		form.label(0, 50, "This is not required but is necessary if you want to have", 1, true);
		form.label(0, 65, "access to account/password recovery.", 1, true);
		registrationStatus = form.label(0, 89, "", 4, true);
		registrationDetail = form.label(0, 106, "", 1, true);
		create = form.button(-72, 135, 134, 32, "Create Account", 4);
		cancelRegistration = form.button(72, 135, 134, 32, "Cancel", 4);

		AccountEntryLayout confirm = new AccountEntryLayout(surface, 12, x, y, scale);
		confirmation = confirm.panel;
		confirm.label(0, -28, "Are you sure you don't want to link a Discord account?", 4, true);
		continueWithoutDiscord = confirm.button(-61, 15, 110, 32, "Yes", 4);
		returnToRegistration = confirm.button(61, 15, 110, 32, "No", 4);

		AccountEntryLayout receipt = new AccountEntryLayout(surface, 14, x, y, scale);
		pairingReceipt = receipt.panel;
		receipt.background(0, 0, 420, 184);
		receipt.label(0, -66, "Account created", 5, false);
		pairingInstructions = receipt.label(0, -38, "", 4, false);
		pairingCommand = receipt.label(0, -12, "", 5, false);
		pairingDmOption = receipt.label(0, 12, "", 1, false);
		receipt.label(0, 32, "Discord DMs are required to link. You can still play.", 1, false);
		acknowledgePairing = receipt.button(0, 62, 110, 30, "OK", 4);

		AccountEntryLayout reset = new AccountEntryLayout(surface, 16, x, y, scale);
		recovery = reset.panel;
		reset.label(0, -81, "I forgot my password", 5, true);
		recoveryUsername = reset.field(0, -36, 310, 12, "Username", false);
		sendRecovery = reset.button(-61, 7, 110, 32, "Send", 4);
		backToLogin = reset.button(61, 7, 110, 32, "Back", 4);
		recoveryStatus = reset.label(0, 47, "", 1, true);
		reset.label(0, 66, "Discord DMs must be enabled for account recovery.", 1, true);
	}

	void startRegistration() {
		confirming = false;
		pendingPairingCode = "";
		pairingReceipt.setText(pairingCommand, "");
		escape.set(false);
		registration.setText(username, "");
		registration.setText(password, "");
		registration.setText(repeatPassword, "");
		registration.setText(discord, "");
		registration.setFocus(username);
		showRegistrationStatus("", "");
	}

	void startRecovery(String loginUsername) {
		escape.set(false);
		recovery.setText(recoveryUsername, loginUsername);
		recovery.setText(recoveryStatus, "");
		recovery.setFocus(recoveryUsername);
	}

	void keyPressed(int screen, int key, int keyCode) {
		if (screen == 1 && !pendingPairingCode.isEmpty()) return;
		if (key == 27 || keyCode == 27) {
			escape.set(true);
		} else if (screen == 1 && !confirming) {
			registration.keyPress(key, passwordSymbols);
		} else if (screen == 4) {
			recovery.keyPress(key);
		}
	}

	void drawRegistration() {
		if (!pendingPairingCode.isEmpty()) pairingReceipt.drawPanel();
		else (confirming ? confirmation : registration).drawPanel();
	}

	void showPairingReceipt(String code) {
		startRegistration();
		pendingPairingCode = code;
		boolean shortCode = code.length() == 4;
		pairingReceipt.setText(pairingInstructions, shortCode
			? "In the Spoiled Milk Discord, use /pair with this code"
			: "Message Spoiled Bot on Discord with");
		pairingReceipt.setText(pairingCommand, shortCode ? code : "!pair " + code);
		pairingReceipt.setText(pairingDmOption, shortCode ? "Or DM Spoiled Bot with !pair " + code : "");
	}

	static boolean validPairingReceiptCode(String code) {
		return code.matches("[A-Z2-9]{4}|[a-z2-9]{16}");
	}

	String pendingPairingCode() {
		return pendingPairingCode;
	}
	void drawRecovery() {
		recovery.drawPanel();
	}

	RegistrationAction updateRegistration(int x, int y, int down, int click, boolean enter,
										  boolean acceptsEmptyEmail, boolean discordAvailable) {
		boolean cancelled = escape.getAndSet(false);
		if (!pendingPairingCode.isEmpty()) {
			pairingReceipt.handleMouse(x, y, down, click);
			return pairingReceipt.isClicked(acknowledgePairing) ? RegistrationAction.ACKNOWLEDGE : RegistrationAction.NONE;
		}
		if (confirming) {
			confirmation.handleMouse(x, y, down, click);
			if (confirmation.isClicked(continueWithoutDiscord)) {
				confirming = false;
				return RegistrationAction.CREATE;
			}
			if (confirmation.isClicked(returnToRegistration) || cancelled) {
				confirming = false;
				registration.setFocus(discord);
			}
			return RegistrationAction.NONE;
		}
		registration.handleMouse(x, y, down, click);
		if (registration.isClicked(cancelRegistration) || cancelled) return RegistrationAction.CANCEL;
		if (registration.isClicked(username)) {
			registration.setFocus(password);
			return RegistrationAction.NONE;
		}
		if (registration.isClicked(password)) {
			registration.setFocus(repeatPassword);
			return RegistrationAction.NONE;
		}
		if (registration.isClicked(repeatPassword)) {
			registration.setFocus(discord);
			return RegistrationAction.NONE;
		}
		if (registration.isClicked(create) || registration.isClicked(discord) || enter) {
			if (!username().matches("[A-Za-z0-9 ]{2,12}")) {
				showRegistrationStatus("Choose a username of 2 to 12 characters.", "");
				registration.setFocus(username);
			} else if (!AccountPassword.valid(password(), 4, passwordSymbols)) {
				showRegistrationStatus(passwordRequirements, "");
				registration.setFocus(password);
			} else if (!password().equals(repeatPassword())) {
				showRegistrationStatus("The passwords do not match.", "");
				registration.setFocus(repeatPassword);
			} else if (!acceptsEmptyEmail) {
				showRegistrationStatus("Account creation here is pending.", "This server still requires legacy registration.");
			} else if (!discordName().isEmpty() && discordAvailable
				&& (!discordName().matches("[a-z0-9_.]{2,32}") || discordName().contains(".."))) {
				showRegistrationStatus("Enter your Discord username.", "Use your username from Discord Settings.");
				registration.setFocus(discord);
			} else if (!discordName().isEmpty() || !discordAvailable) {
				return RegistrationAction.CREATE;
			} else {
				showRegistrationStatus("", "");
				confirming = true;
			}
		}
		return RegistrationAction.NONE;
	}

	RecoveryAction updateRecovery(int x, int y, int down, int click, boolean enter) {
		recovery.handleMouse(x, y, down, click);
		if (recovery.isClicked(backToLogin) || escape.getAndSet(false)) return RecoveryAction.BACK;
		if (recovery.isClicked(sendRecovery) || recovery.isClicked(recoveryUsername) || enter) {
			if (recoveryName().matches("[A-Za-z0-9 ]{2,12}")) return RecoveryAction.SEND;
			recovery.setText(recoveryStatus, "Enter your game username.");
		}
		return RecoveryAction.NONE;
	}

	String recoveryName() {
		return recovery.getControlText(recoveryUsername).trim();
	}

	void showRecoveryResult(boolean submitted) {
		recovery.setText(recoveryStatus, submitted ? RECOVERY_RECEIPT : "Discord recovery is temporarily unavailable.");
	}

	String discordName() {
		return registration.getControlText(discord).trim().toLowerCase(java.util.Locale.ROOT);
	}

	String username() {
		return registration.getControlText(username).trim();
	}

	String password() {
		return registration.getControlText(password);
	}

	String repeatPassword() {
		return registration.getControlText(repeatPassword);
	}

	void showRegistrationStatus(String status, String detail) {
		registration.setText(registrationStatus, status);
		registration.setText(registrationDetail, detail);
	}
}
