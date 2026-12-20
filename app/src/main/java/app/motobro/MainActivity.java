package app.motobro;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView label = new TextView(this);
        label.setText("Motobro");
        label.setTextColor(Color.WHITE);
        label.setTextSize(32);
        label.setPadding(48, 48, 48, 48);
        label.setBackgroundColor(Color.rgb(9, 9, 11));
        setContentView(label);
    }
}
