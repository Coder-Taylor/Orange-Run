package com.codertaylor.orangerun;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Window;

public final class MainActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(242, 240, 234));
        window.setNavigationBarColor(Color.rgb(242, 240, 234));
        KitMotionView view = new KitMotionView(this);
        setContentView(view);
    }
}
