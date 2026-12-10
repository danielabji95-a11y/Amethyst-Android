package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.dialogOnUiThread;
import static net.kdt.pojavlaunch.Tools.hasMods;
import static net.kdt.pojavlaunch.Tools.hasNoOnlineProfileDialog;
import static net.kdt.pojavlaunch.Tools.hasOnlineProfile;
import static net.kdt.pojavlaunch.Tools.openPath;
import static net.kdt.pojavlaunch.Tools.runOnUiThread;
import static net.kdt.pojavlaunch.Tools.shareLog;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcVersionSpinner;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.modloaders.LWJGL3ifyUtils;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.value.MinecraftAccount;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;
import java.util.List;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private static final String PREF_WALLPAPER = "launcher_wallpaper";
    private static final int[] WALLPAPER_RES = {
            R.drawable.uni_wall_1, R.drawable.uni_wall_2, R.drawable.uni_wall_3,
            R.drawable.uni_wall_4, R.drawable.uni_wall_5, R.drawable.uni_wall_6
    };
    private static final int[] WALLPAPER_THUMBS = {
            R.drawable.uni_wall_1_thumb, R.drawable.uni_wall_2_thumb, R.drawable.uni_wall_3_thumb,
            R.drawable.uni_wall_4_thumb, R.drawable.uni_wall_5_thumb, R.drawable.uni_wall_6_thumb
    };
    private static final String[] WALLPAPER_NAMES = {
            "Ilha ao amanhecer", "Noite com lanternas", "Aurora na neve",
            "Deserto ao pôr do sol", "Nether", "Cristais"
    };

    private mcVersionSpinner mVersionSpinner;
    private ImageView mWallpaperView;
    private final ActivityResultLauncher<String> mPickWallpaper = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) importWallpaper(uri);
            });
    private TextView mHeroTitle;
    private TextView mAccountName;
    private ImageView mAccountFace;
    private final SharedPreferences.OnSharedPreferenceChangeListener mAccountListener = (prefs, key) -> {
        View root = getView();
        if (root != null) root.post(this::updateHeader);
    };

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.discord_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);
        mHeroTitle = view.findViewById(R.id.hero_title);
        mAccountName = view.findViewById(R.id.account_card_name);
        mAccountFace = view.findViewById(R.id.account_card_face);
        updateHeader();

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.discord_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        if (hasOnlineProfile()) {
            mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
            mInstallJarButton.setOnLongClickListener(v -> {
                runInstallerWithConfirmation(true);
                return true;
            });
        } else mInstallJarButton.setOnClickListener(v -> hasNoOnlineProfileDialog(requireActivity()));
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> {
            if (Tools.hasMods("sodium") && !(LauncherPreferences.DEFAULT_PREF.getBoolean("sodium_override", false))) {
                AlertDialog sodiumWarningDialog = new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.sodium_warning_title)
                        .setMessage(R.string.sodium_warning_message)
                        .setNeutralButton(R.string.delete_sodium, (d,w)-> {
                            Tools.deleteSodiumMods();
                            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
                        })
                        .create();
                sodiumWarningDialog.show();
            } else ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
        });

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> {
            if (Tools.isDemoProfile(v.getContext())){ // Say a different message when on demo profile since they might see the hidden demo folder
                hasNoOnlineProfileDialog(getActivity(), getString(R.string.demo_unsupported), getString(R.string.change_account));
            } else if (!hasOnlineProfile()) { // Otherwise display the generic pop-up to log in
                hasNoOnlineProfileDialog(requireActivity());
            } else openPath(v.getContext(), getCurrentProfileDirectory(), false);

        });


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });

        mWallpaperView = view.findViewById(R.id.bg_wallpaper);
        applyWallpaper();
        ImageButton wallpaperButton = view.findViewById(R.id.wallpaper_button);
        if (wallpaperButton != null) wallpaperButton.setOnClickListener(v -> showWallpaperDialog());

        playIntro(view);
    }

    private File getCurrentProfileDirectory() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null);
        if(!Tools.isValidString(currentProfile)) return new File(Tools.DIR_GAME_NEW);
        LauncherProfiles.load();
        MinecraftProfile profileObject = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if(profileObject == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObject);
    }

    @Override
    public void onResume() {
        super.onResume();
        mVersionSpinner.reloadProfiles();
        updateHeader();
        if (getContext() != null) {
            PojavProfile.getPrefs(requireContext()).registerOnSharedPreferenceChangeListener(mAccountListener);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (getContext() != null) {
            PojavProfile.getPrefs(requireContext()).unregisterOnSharedPreferenceChangeListener(mAccountListener);
        }
    }

    /** Aplica o papel de parede escolhido (um dos prontos ou o importado da galeria). */
    private void applyWallpaper() {
        if (mWallpaperView == null || getContext() == null) return;
        String choice = LauncherPreferences.DEFAULT_PREF.getString(PREF_WALLPAPER, "0");
        if ("custom".equals(choice)) {
            File file = new File(requireContext().getFilesDir(), "wallpaper_custom.jpg");
            if (file.exists()) {
                Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bitmap != null) {
                    mWallpaperView.setImageBitmap(bitmap);
                    return;
                }
            }
        }
        int index = 0;
        try {
            index = Integer.parseInt(choice);
        } catch (NumberFormatException ignored) {
        }
        if (index < 0 || index >= WALLPAPER_RES.length) index = 0;
        mWallpaperView.setImageResource(WALLPAPER_RES[index]);
    }

    private void showWallpaperDialog() {
        final Context ctx = requireContext();
        final float d = getResources().getDisplayMetrics().density;
        final AlertDialog[] holder = new AlertDialog[1];

        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        int pad = (int) (14 * d);
        row.setPadding(pad, pad, pad, pad);
        scroll.addView(row);

        for (int i = 0; i < WALLPAPER_RES.length; i++) {
            final int index = i;
            android.widget.FrameLayout tile = new android.widget.FrameLayout(ctx);
            android.widget.LinearLayout.LayoutParams lp =
                    new android.widget.LinearLayout.LayoutParams((int) (184 * d), (int) (88 * d));
            lp.setMarginEnd((int) (10 * d));
            tile.setLayoutParams(lp);
            tile.setBackgroundResource(R.drawable.bg_thumb);
            tile.setClipToOutline(true);

            ImageView image = new ImageView(ctx);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageResource(WALLPAPER_THUMBS[i]);
            tile.addView(image, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

            TextView label = new TextView(ctx);
            label.setText(WALLPAPER_NAMES[i]);
            label.setTextColor(0xFFFFFFFF);
            label.setTextSize(12);
            label.setShadowLayer(4f, 0f, 1f, 0xCC000000);
            label.setPadding((int) (10 * d), 0, (int) (10 * d), (int) (8 * d));
            android.widget.FrameLayout.LayoutParams llp = new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.BOTTOM | android.view.Gravity.START);
            tile.addView(label, llp);

            tile.setOnClickListener(v -> {
                LauncherPreferences.DEFAULT_PREF.edit()
                        .putString(PREF_WALLPAPER, String.valueOf(index)).apply();
                applyWallpaper();
                if (holder[0] != null) holder[0].dismiss();
            });
            row.addView(tile);
        }

        TextView gallery = new TextView(ctx);
        gallery.setText("Escolher da galeria");
        gallery.setTextColor(0xFFE5E7EB);
        gallery.setTextSize(13);
        gallery.setGravity(android.view.Gravity.CENTER);
        gallery.setBackgroundResource(R.drawable.bg_field);
        gallery.setLayoutParams(new android.widget.LinearLayout.LayoutParams((int) (140 * d), (int) (88 * d)));
        gallery.setOnClickListener(v -> {
            if (holder[0] != null) holder[0].dismiss();
            mPickWallpaper.launch("image/*");
        });
        row.addView(gallery);

        holder[0] = new AlertDialog.Builder(ctx)
                .setTitle("Papel de parede")
                .setView(scroll)
                .setNegativeButton("Fechar", null)
                .create();
        holder[0].show();
        if (holder[0].getWindow() != null) {
            holder[0].getWindow().setBackgroundDrawableResource(R.drawable.bg_popup_menu);
        }
    }

    /** Copia a imagem escolhida na galeria (reduzida) para dentro do app. */
    private void importWallpaper(Uri uri) {
        final Context appContext = requireContext().getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                int sample = 1;
                while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2;
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                Bitmap bitmap;
                try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
                    bitmap = BitmapFactory.decodeStream(in, null, options);
                }
                if (bitmap != null) {
                    File out = new File(appContext.getFilesDir(), "wallpaper_custom.jpg");
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                    }
                    bitmap.recycle();
                }
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            runOnUiThread(() -> {
                if (success) {
                    LauncherPreferences.DEFAULT_PREF.edit().putString(PREF_WALLPAPER, "custom").apply();
                    if (isAdded()) applyWallpaper();
                } else {
                    Toast.makeText(appContext, "Não consegui usar essa imagem.", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    /** Animacao de entrada: os elementos aparecem deslizando, um depois do outro. */
    private void playIntro(View root) {
        int[] ids = {R.id.side_bar, R.id.hero_title, R.id.hero_subtitle, R.id.wallpaper_button,
                R.id.cards_row, R.id._background_display_view, R.id.mc_version_spinner,
                R.id.edit_profile_button, R.id.play_button};
        float density = getResources().getDisplayMetrics().density;
        long delay = 0;
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v == null) continue;
            float dx = id == R.id.side_bar ? -24 * density : 0f;
            boolean slideUp = id == R.id.cards_row || id == R.id._background_display_view
                    || id == R.id.mc_version_spinner || id == R.id.edit_profile_button
                    || id == R.id.play_button;
            v.setAlpha(0f);
            v.setTranslationX(dx);
            v.setTranslationY(slideUp ? 24 * density : 0f);
            v.animate().alpha(1f).translationX(0f).translationY(0f)
                    .setStartDelay(delay).setDuration(380).start();
            delay += 50;
        }
    }

    /** Atualiza a saudacao (Bom dia/Boa tarde/Boa noite), o nome e o rosto da conta ativa. */
    private void updateHeader() {
        if (getContext() == null) return;
        String username = null;
        Bitmap face = null;
        try {
            MinecraftAccount account = PojavProfile.getCurrentProfileContent(requireContext(), null);
            if (account != null && account.username != null && !account.username.equals("0") && !account.isDemo()) {
                username = account.username;
                face = account.getSkinFace();
            }
        } catch (Exception ignored) {
        }
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting;
        if (hour >= 5 && hour < 12) greeting = "Bom dia";
        else if (hour >= 12 && hour < 18) greeting = "Boa tarde";
        else greeting = "Boa noite";
        if (mHeroTitle != null) mHeroTitle.setText(username != null ? greeting + ", " + username : greeting);
        if (mAccountName != null) mAccountName.setText(username != null ? username : "Nenhuma conta");
        if (mAccountFace != null && face != null) mAccountFace.setImageBitmap(face);
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }
}
