package com.josywtf.webkitty;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

abstract class StyledActivity extends Activity {
    protected static final int BG = 0xff0b0d13, CARD = 0xff191e2a, BORDER = 0xff30384a;
    protected static final int TEXT = 0xfff4f6fb, MUTED = 0xffaeb9cb;
    protected static final int CONTROL = 0xff252d3e, SELECTED = 0xff2a406a, ACCENT = 0xff9dbbff;
    protected static final int BLUE = 0xff3469dd, GREEN = 0xff75e3b4, RED = 0xffffb3ae;
    protected ScrollView pageScroll;
    protected LinearLayout createScreen() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        ScrollView scroll = new ScrollView(this);
        pageScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        root.setPadding(dp(20),dp(20),dp(20),dp(24));
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            root.setPadding(dp(20)+insets.getSystemWindowInsetLeft(),
                    dp(20)+insets.getSystemWindowInsetTop(),
                    dp(20)+insets.getSystemWindowInsetRight(),
                    dp(24)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.requestApplyInsets();
        return root;
    }

    protected LinearLayout card() {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff1d2330,CARD});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1),BORDER);
        v.setBackground(bg);
        v.setElevation(dp(6));
        return v;
    }
    protected View step(String number,String description) {
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        TextView circle=text(number,13,0xffd5e4ff,true);
        circle.setGravity(Gravity.CENTER);
        circle.setBackground(shape(SELECTED,0,20));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(28),dp(28));
        lp.rightMargin=dp(12);
        row.addView(circle,lp);
        TextView body=text(description,15,TEXT,false);
        body.setLineSpacing(dp(2),1f);
        row.addView(body,new LinearLayout.LayoutParams(0,-2,1f));
        return row;
    }
    protected GradientDrawable shape(int color,int border,int radius) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (border!=0) d.setStroke(dp(1),border);
        return d;
    }
    protected RippleDrawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(color,0,radius),shape(Color.WHITE,0,radius));
    }
    protected Button button(String label,int color,int textColor,int size) {
        Button b=new Button(this);
        b.setText(label); b.setTextColor(textColor); b.setTextSize(size);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setMinHeight(dp(52)); b.setMinimumHeight(dp(52));
        b.setPadding(dp(14),dp(12),dp(14),dp(12));
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(ripple(color,16));
        b.setElevation(dp(2));
        return b;
    }
    protected TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if (bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    protected void add(LinearLayout parent,View child,int margin) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.bottomMargin=dp(margin);parent.addView(child,lp);
    }
    protected int dp(int n) { return (int)(n*getResources().getDisplayMetrics().density+0.5f); }
}
