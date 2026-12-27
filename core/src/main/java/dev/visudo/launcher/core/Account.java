package dev.visudo.launcher.core;

/**
 * A signed-in player who owns the game.
 *
 * @param expiresAt when the game token stops working, in milliseconds
 * @param skinUrl address of the skin picture, or null
 * @param slim true for the model with thin arms
 */
public record Account(String name, String uuid, String minecraftToken, long expiresAt, String refreshToken,
                      String skinUrl, boolean slim) {
    boolean fresh() {
        return System.currentTimeMillis() < expiresAt - 5 * 60_000;
    }

    @Override
    public String toString() {
        // Tokens must never reach a log file.
        return "Account[" + name + "]";
    }
}
