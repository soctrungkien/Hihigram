package android.widget;
import android.content.Context;
public class TextView extends android.view.View {
public String text, description;
public TextView(Context context) { super(context); }
public void setTextSize(int unit, float size) {} public void setGravity(int value) {}
public void setPadding(int a, int b, int c, int d) {} public void setMaxLines(int lines) {}
public void setText(CharSequence value) { text = value.toString(); }
public void setContentDescription(CharSequence value) { description = value.toString(); }
public void setTextColor(int color) {}
}
