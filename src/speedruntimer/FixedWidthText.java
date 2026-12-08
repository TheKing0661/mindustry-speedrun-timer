package speedruntimer;

import arc.func.Prov;
import arc.graphics.Color;
import arc.scene.ui.Label;
import arc.scene.ui.layout.Table;
import arc.util.Align;

/**
 * Draws a time string with every character in a fixed-width cell, so the text and the box
 * around it never shift as digits change (the game font is not monospaced).
 */
public class FixedWidthText extends Table{
    private final Label.LabelStyle style;
    private final float scale;
    private final Prov<String> text;
    private final Prov<Color> color;

    private final float digitWidth;
    private final float colonWidth;
    private final float dotWidth;

    private static final String[] CHAR_STRINGS = new String[128];
    static{
        for(int i = 0; i < CHAR_STRINGS.length; i++) CHAR_STRINGS[i] = String.valueOf((char)i);
    }

    private Label[] chars = new Label[0];
    private char[] shown = new char[0];
    private String layout = "";

    public FixedWidthText(Label.LabelStyle style, float scale, Prov<String> text, Prov<Color> color){
        this.style = style;
        this.scale = scale;
        this.text = text;
        this.color = color;

        float widest = 0f;
        for(char c = '0'; c <= '9'; c++){
            widest = Math.max(widest, measure(String.valueOf(c)));
        }
        digitWidth = widest;
        colonWidth = measure(":");
        dotWidth = measure(".");

        left();
        update(this::refresh);
        refresh();
    }

    private float measure(String s){
        Label l = new Label(s, style);
        l.setFontScale(scale);
        return l.getPrefWidth();
    }

    private void refresh(){
        String s = text.get();
        Color c = color.get();

        //rebuild cells only when the layout changes, e.g. when hours appear
        if(!sameLayout(s)){
            layout = s;
            clearChildren();
            chars = new Label[s.length()];
            shown = new char[s.length()];
            for(int i = 0; i < s.length(); i++){
                char ch = s.charAt(i);
                Label l = new Label("", style);
                l.setFontScale(scale);
                l.setAlignment(Align.center);
                chars[i] = l;
                float w = ch == ':' ? colonWidth : ch == '.' ? dotWidth : digitWidth;
                add(l).width(w);
            }
            invalidateHierarchy();
        }

        //only touch the characters that changed
        for(int i = 0; i < chars.length; i++){
            char ch = s.charAt(i);
            if(shown[i] != ch){
                shown[i] = ch;
                chars[i].setText(ch < CHAR_STRINGS.length ? CHAR_STRINGS[ch] : String.valueOf(ch));
            }
            chars[i].setColor(c);
        }
    }

    /** Same length and separators in the same places as the current cells. */
    private boolean sameLayout(String s){
        if(s.length() != layout.length()) return false;
        for(int i = 0; i < s.length(); i++){
            char a = s.charAt(i), b = layout.charAt(i);
            boolean digitA = a >= '0' && a <= '9', digitB = b >= '0' && b <= '9';
            if(digitA != digitB || (!digitA && a != b)) return false;
        }
        return true;
    }
}
