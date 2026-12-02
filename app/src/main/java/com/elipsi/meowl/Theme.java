package com.elipsi.meowl;

/** Цвета меню и облачков под каждый скин. */
public class Theme {
    public final int bg, border, accent, accentText, chip, chipText, text, sub;
    public final int bubbleBot, bubbleUser, bubbleSys, inputBg, inputText, hint;
    public final int speechBg, speechBorder, speechText;
    public final String emoji;

    private Theme(String emoji, int bg, int border, int accent, int accentText, int chip, int chipText,
                  int text, int sub, int bubbleBot, int bubbleUser, int bubbleSys,
                  int inputBg, int inputText, int hint, int speechBg, int speechBorder, int speechText) {
        this.emoji = emoji;
        this.bg = bg; this.border = border; this.accent = accent; this.accentText = accentText;
        this.chip = chip; this.chipText = chipText; this.text = text; this.sub = sub;
        this.bubbleBot = bubbleBot; this.bubbleUser = bubbleUser; this.bubbleSys = bubbleSys;
        this.inputBg = inputBg; this.inputText = inputText; this.hint = hint;
        this.speechBg = speechBg; this.speechBorder = speechBorder; this.speechText = speechText;
    }

    public static Theme of(String skin) {
        switch (skin) {
            case "xmas":
                return new Theme("🎄",
                        0xFF123F2B, 0xFFE53935, 0xFFD32F2F, 0xFFFFFFFF, 0xFF1D5A3E, 0xFFFFFFFF,
                        0xFFFFFFFF, 0xFFC9E8D3, 0xFFFFFFFF, 0xFFFFD6D6, 0xFF0D2F20,
                        0xFFFFFFFF, 0xFF16301F, 0xFF8FA89A,
                        0xFFFFFFFF, 0xFFD32F2F, 0xFF123F2B);
            case "angel":
                return new Theme("😇",
                        0xFFFFFCF2, 0xFFE5B92B, 0xFFD9A514, 0xFFFFFFFF, 0xFFFFF0C4, 0xFF5A4612,
                        0xFF4A3B12, 0xFF9A8450, 0xFFFFFFFF, 0xFFFFEAA8, 0xFFFFF6DA,
                        0xFFFFFFFF, 0xFF4A3B12, 0xFFC2B183,
                        0xFFFFFDF4, 0xFFE5B92B, 0xFF5A4612);
            case "demon":
                return new Theme("😈",
                        0xFF140506, 0xFFFF1A1A, 0xFFB80000, 0xFFFFFFFF, 0xFF3A0A0C, 0xFFFFD0D0,
                        0xFFFFE5E5, 0xFFFF7A7A, 0xFF2A0B0D, 0xFF5A0B0E, 0xFF1F0708,
                        0xFF240809, 0xFFFFE5E5, 0xFF9A4A4A,
                        0xFF1A0607, 0xFFFF1A1A, 0xFFFFD0D0);
            case "alien":
                return new Theme("👽",
                        0xFF061A08, 0xFF39FF14, 0xFF39D21F, 0xFF041004, 0xFF0F3A12, 0xFFB8FFB0,
                        0xFFD2FFD0, 0xFF7CFF7C, 0xFF0C2A0E, 0xFF1F5A1A, 0xFF081F0A,
                        0xFF0C2A0E, 0xFFD2FFD0, 0xFF5E9E5E,
                        0xFF0A220C, 0xFF39FF14, 0xFFB8FFB0);
            default:
                return new Theme("🦉",
                        0xFFFFF6EA, 0xFFA8782C, 0xFFD9673F, 0xFFFFFFFF, 0xFFF3E2C7, 0xFF2A1E14,
                        0xFF2A1E14, 0xFF7A6250, 0xFFFFFFFF, 0xFFFFD9B0, 0xFFF7EBDA,
                        0xFFFFFFFF, 0xFF2A1E14, 0xFFB0A090,
                        0xFFFFFFFF, 0xFF2A1E14, 0xFF2A1E14);
        }
    }
}
