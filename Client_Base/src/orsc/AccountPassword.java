package orsc;

import com.openrsc.data.DataOperations;

final class AccountPassword {
	private AccountPassword() {
	}

	static boolean valid(String password, int minimum, boolean symbols) {
		return password.length() >= minimum && password.length() <= 20
			&& password.matches(symbols ? "[!-~]+" : "[A-Za-z0-9_]+");
	}

	static String padded(String password, boolean symbols) {
		if (!symbols) return DataOperations.addCharacters(password, 20);
		StringBuilder field = new StringBuilder(20);
		for (int index = 0; index < Math.min(password.length(), 20); index++) {
			char character = password.charAt(index);
			field.append(character >= '!' && character <= '~' ? character : '_');
		}
		while (field.length() < 20) field.append(' ');
		return field.toString();
	}
}
