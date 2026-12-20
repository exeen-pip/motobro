package app.motobro;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

public final class LocaleManager {
    private LocaleManager() {
    }

    @SuppressLint("AppBundleLocaleChanges")
    public static Context attach(Context context) {
        String language = new AppPreferences(context).getLanguage();
        Locale locale = "en".equals(language) ? Locale.ENGLISH : new Locale("ru");
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return context.createConfigurationContext(configuration);
    }
}
