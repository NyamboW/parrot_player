package com.attomaticsystems.parrotplayer;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Minimal, clean dark dialog system inspired by classic native audio players:
 * dark charcoal surface, theme-colored title & borderless text actions,
 * clean bottom-underlined inputs, and flat list rows with simple ticks.
 */
public final class ParrotModalHelper {

    private static final int COLOR_SURFACE = Color.parseColor("#23252A");
    private static final int COLOR_TEXT_PRIMARY = Color.parseColor("#ECEFF4");
    private static final int COLOR_TEXT_SECONDARY = Color.parseColor("#B4BAC6");
    private static final int COLOR_TEXT_MUTED = Color.parseColor("#8A92A1");
    private static final int COLOR_ICON_MUTED = Color.parseColor("#9AA3B5");
    private static final int COLOR_DANGER = Color.parseColor("#EF5350");

    public interface TextInputCallback {
        void onSubmitted(String text);
    }

    public interface ItemClickCallback {
        void onItemSelected(int index);
    }

    public interface MultiChoiceCallback {
        void onConfirmed(boolean[] checkedItems);
    }

    private ParrotModalHelper() {}

    private static boolean isContextValid(Context context) {
        if (context == null) return false;
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            return !activity.isFinishing() && !activity.isDestroyed();
        }
        return true;
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable createRoundedRect(int fillColor, float radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    private static Drawable createFlatRipple(Context context, float radiusPx) {
        GradientDrawable content = createRoundedRect(Color.TRANSPARENT, radiusPx);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            GradientDrawable mask = createRoundedRect(Color.WHITE, radiusPx);
            return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#22FFFFFF")), content, mask);
        }
        return content;
    }

    /**
     * Clean single-line bottom underline drawable in the theme accent color (transparent body).
     */
    public static Drawable createUnderlineDrawable(Context context, final int lineColor) {
        final int lineHeight = Math.max(2, dp(context, 1.5f));
        final android.graphics.Paint paint = new android.graphics.Paint();
        paint.setColor(lineColor);
        paint.setStyle(android.graphics.Paint.Style.FILL);
        return new Drawable() {
            @Override
            public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
                android.graphics.Rect b = getBounds();
                canvas.drawRect(b.left, b.bottom - lineHeight, b.right, b.bottom, paint);
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(@Nullable android.graphics.ColorFilter colorFilter) {
                paint.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }
        };
    }

    private static Dialog createBaseDialog(Context context, LinearLayout rootCard, boolean cancelable) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(rootCard);
        dialog.setCancelable(cancelable);
        dialog.setCanceledOnTouchOutside(cancelable);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int width = Math.min((int) (dm.widthPixels * 0.90f), dp(context, 420));
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setDimAmount(0.68f);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return dialog;
    }

    private static LinearLayout createDialogCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(context, 22);
        int padTop = dp(context, 20);
        int padBottom = dp(context, 12);
        card.setPadding(padH, padTop, padH, padBottom);
        card.setBackground(createRoundedRect(COLOR_SURFACE, dp(context, 18)));
        return card;
    }

    private static void addHeader(Context context, LinearLayout card, String title, @Nullable String subtitle) {
        int accent = AccentColorHelper.getAccentColor(context);

        TextView txtTitle = new TextView(context);
        txtTitle.setText(title);
        txtTitle.setTextColor(accent);
        txtTitle.setTextSize(18f);
        txtTitle.setTypeface(null, Typeface.BOLD);
        card.addView(txtTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView txtSub = new TextView(context);
            txtSub.setText(subtitle);
            txtSub.setTextColor(COLOR_TEXT_SECONDARY);
            txtSub.setTextSize(14f);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(context, 6);
            txtSub.setLayoutParams(subLp);
            card.addView(txtSub);
        }
    }

    /**
     * Borderless uppercase flat text button in theme accent color (e.g., CANCEL / OK).
     */
    public static TextView createTextButton(Context context, String label, int textColor) {
        TextView btn = new TextView(context);
        btn.setText(label != null ? label.toUpperCase(Locale.ROOT) : "");
        btn.setTextColor(textColor);
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setMinWidth(dp(context, 64));
        btn.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));
        btn.setBackground(createFlatRipple(context, dp(context, 6)));
        return btn;
    }

    /**
     * Minimal text input dialog (Create Playlist, Rename Playlist, Save Queue as Playlist).
     */
    public static void showTextInputDialog(final Context context,
                                           String title,
                                           @Nullable String subtitle,
                                           String hint,
                                           @Nullable String initialText,
                                           String positiveLabel,
                                           @Nullable String neutralLabel,
                                           @Nullable Runnable onNeutralClick,
                                           final TextInputCallback onConfirm) {
        if (!isContextValid(context)) return;
        int accent = AccentColorHelper.getAccentColor(context);
        LinearLayout card = createDialogCard(context);

        addHeader(context, card, title, subtitle);

        final EditText input = new EditText(context);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(context, 10);
        input.setLayoutParams(inputLp);
        input.setHint(hint);
        input.setHintTextColor(COLOR_TEXT_MUTED);
        input.setTextColor(COLOR_TEXT_PRIMARY);
        input.setTextSize(16f);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setPadding(dp(context, 2), dp(context, 8), dp(context, 2), dp(context, 8));
        input.setBackground(createUnderlineDrawable(context, accent));
        if (initialText != null && !initialText.isEmpty()) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }
        card.addView(input);

        final Dialog dialog = createBaseDialog(context, card, true);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 18);
        btnRow.setLayoutParams(rowLp);

        if (neutralLabel != null && onNeutralClick != null) {
            TextView btnNeutral = createTextButton(context, neutralLabel, COLOR_TEXT_SECONDARY);
            LinearLayout.LayoutParams neutralLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            btnNeutral.setLayoutParams(neutralLp);
            btnNeutral.setOnClickListener(v -> {
                dialog.dismiss();
                onNeutralClick.run();
            });
            btnRow.addView(btnNeutral);

            View spacer = new View(context);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            btnRow.addView(spacer);
        }

        TextView btnCancel = createTextButton(context, "Cancel", accent);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnRow.addView(btnCancel);

        TextView btnConfirm = createTextButton(context, positiveLabel, accent);
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        confirmLp.setMarginStart(dp(context, 4));
        btnConfirm.setLayoutParams(confirmLp);

        final Runnable submitAction = () -> {
            String value = input.getText() != null ? input.getText().toString().trim() : "";
            if (value.isEmpty()) {
                Toast.makeText(context, "Please enter a name", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            if (onConfirm != null) {
                onConfirm.onSubmitted(value);
            }
        };

        btnConfirm.setOnClickListener(v -> submitAction.run());
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitAction.run();
                return true;
            }
            return false;
        });
        btnRow.addView(btnConfirm);
        card.addView(btnRow);

        dialog.setOnShowListener(d -> input.postDelayed(() -> {
            input.requestFocus();
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 100));

        dialog.show();
    }

    /**
     * Minimal "Add to Playlist" dialog with a clean flat "+ New Playlist" row and playlist list.
     */
    public static void showAddToPlaylistDialog(final Context context,
                                               final ArrayList<String> songPaths,
                                               @Nullable final Runnable onPlaylistUpdated) {
        if (!isContextValid(context) || songPaths == null || songPaths.isEmpty()) return;
        final int accent = AccentColorHelper.getAccentColor(context);
        final PlaylistManager playlistManager = new PlaylistManager(context);
        final ArrayList<String> playlists = playlistManager.getPlaylists();

        LinearLayout card = createDialogCard(context);
        String sub = songPaths.size() == 1 ? "1 track selected" : (songPaths.size() + " tracks selected");
        addHeader(context, card, "Add to Playlist", sub);

        final Dialog dialog = createBaseDialog(context, card, true);

        LinearLayout createRow = new LinearLayout(context);
        createRow.setOrientation(LinearLayout.HORIZONTAL);
        createRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams createLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        createLp.topMargin = dp(context, 12);
        createRow.setLayoutParams(createLp);
        createRow.setPadding(dp(context, 4), dp(context, 12), dp(context, 4), dp(context, 12));
        createRow.setBackground(createFlatRipple(context, dp(context, 8)));

        ImageView addIcon = new ImageView(context);
        int addIconSize = dp(context, 20);
        LinearLayout.LayoutParams addIconLp = new LinearLayout.LayoutParams(addIconSize, addIconSize);
        addIconLp.setMarginEnd(dp(context, 12));
        addIcon.setLayoutParams(addIconLp);
        addIcon.setImageResource(R.drawable.ic_nav_playlist_add);
        ImageViewCompat.setImageTintList(addIcon, ColorStateList.valueOf(accent));
        createRow.addView(addIcon);

        TextView txtCreate = new TextView(context);
        txtCreate.setText("New Playlist");
        txtCreate.setTextColor(accent);
        txtCreate.setTextSize(15f);
        txtCreate.setTypeface(null, Typeface.BOLD);
        createRow.addView(txtCreate);

        createRow.setOnClickListener(v -> {
            dialog.dismiss();
            showTextInputDialog(
                    context,
                    "Create playlist",
                    "Playlist name:",
                    "New Playlist",
                    null,
                    "OK",
                    null,
                    null,
                    name -> {
                        playlistManager.createPlaylist(name);
                        playlistManager.addSongsToPlaylist(name, songPaths);
                        Toast.makeText(context, songPaths.size() + " added to '" + name + "'", Toast.LENGTH_SHORT).show();
                        if (onPlaylistUpdated != null) {
                            onPlaylistUpdated.run();
                        }
                    }
            );
        });
        card.addView(createRow);

        if (playlists.isEmpty()) {
            TextView emptyView = new TextView(context);
            LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            emptyLp.topMargin = dp(context, 8);
            emptyView.setLayoutParams(emptyLp);
            emptyView.setText("No saved playlists yet.");
            emptyView.setTextColor(COLOR_TEXT_MUTED);
            emptyView.setTextSize(13.5f);
            emptyView.setPadding(dp(context, 4), dp(context, 8), dp(context, 4), dp(context, 6));
            card.addView(emptyView);
        } else {
            ListView listView = new ListView(context);
            listView.setDivider(null);
            listView.setDividerHeight(0);
            listView.setSelector(new ColorDrawable(Color.TRANSPARENT));

            int maxVisibleRows = Math.min(playlists.size(), 5);
            int listHeight = playlists.size() > 5 ? dp(context, maxVisibleRows * 48) : ViewGroup.LayoutParams.WRAP_CONTENT;
            LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, listHeight);
            listLp.topMargin = dp(context, 4);
            listView.setLayoutParams(listLp);

            listView.setAdapter(new BaseAdapter() {
                @Override
                public int getCount() {
                    return playlists.size();
                }

                @Override
                public Object getItem(int position) {
                    return playlists.get(position);
                }

                @Override
                public long getItemId(int position) {
                    return position;
                }

                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    String plName = playlists.get(position);
                    int trackCount = playlistManager.getSongsInPlaylist(plName).size();

                    LinearLayout row = new LinearLayout(context);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(context, 4), dp(context, 12), dp(context, 4), dp(context, 12));
                    row.setBackground(createFlatRipple(context, dp(context, 8)));

                    ImageView icon = new ImageView(context);
                    int iconSize = dp(context, 18);
                    LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                    iconLp.setMarginEnd(dp(context, 12));
                    icon.setLayoutParams(iconLp);
                    icon.setImageResource(R.drawable.ic_nav_playlist_item);
                    ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(COLOR_ICON_MUTED));
                    row.addView(icon);

                    TextView txtName = new TextView(context);
                    txtName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    txtName.setText(plName);
                    txtName.setTextColor(COLOR_TEXT_PRIMARY);
                    txtName.setTextSize(15f);
                    txtName.setSingleLine(true);
                    txtName.setEllipsize(TextUtils.TruncateAt.END);
                    row.addView(txtName);

                    TextView txtCount = new TextView(context);
                    txtCount.setText(trackCount + (trackCount == 1 ? " song" : " songs"));
                    txtCount.setTextColor(COLOR_TEXT_MUTED);
                    txtCount.setTextSize(12.5f);
                    row.addView(txtCount);

                    return row;
                }
            });

            listView.setOnItemClickListener((parent, view, position, id) -> {
                String selectedPlaylist = playlists.get(position);
                playlistManager.addSongsToPlaylist(selectedPlaylist, songPaths);
                Toast.makeText(context, songPaths.size() + " added to '" + selectedPlaylist + "'", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                if (onPlaylistUpdated != null) {
                    onPlaylistUpdated.run();
                }
            });
            card.addView(listView);
        }

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 10);
        btnRow.setLayoutParams(rowLp);

        TextView btnCancel = createTextButton(context, "Cancel", accent);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnRow.addView(btnCancel);
        card.addView(btnRow);

        dialog.show();
    }

    /**
     * Minimal confirmation or information dialog.
     */
    public static void showConfirmDialog(Context context,
                                         String title,
                                         String message,
                                         String positiveLabel,
                                         @Nullable String negativeLabel,
                                         boolean isDestructive,
                                         @Nullable Runnable onPositive,
                                         @Nullable Runnable onNegative,
                                         @Nullable DialogInterface.OnCancelListener onCancel) {
        if (!isContextValid(context)) return;
        int accent = AccentColorHelper.getAccentColor(context);
        LinearLayout card = createDialogCard(context);

        addHeader(context, card, title, null);

        ScrollView scrollView = new ScrollView(context);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollLp.topMargin = dp(context, 12);
        scrollView.setLayoutParams(scrollLp);

        TextView txtMsg = new TextView(context);
        txtMsg.setText(message);
        txtMsg.setTextColor(COLOR_TEXT_SECONDARY);
        txtMsg.setTextSize(14.5f);
        txtMsg.setLineSpacing(dp(context, 3), 1.0f);
        scrollView.addView(txtMsg);
        card.addView(scrollView);

        final Dialog dialog = createBaseDialog(context, card, true);
        if (onCancel != null) {
            dialog.setOnCancelListener(onCancel);
        }

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 16);
        btnRow.setLayoutParams(rowLp);

        if (negativeLabel != null && !negativeLabel.isEmpty()) {
            TextView btnNeg = createTextButton(context, negativeLabel, accent);
            btnNeg.setOnClickListener(v -> {
                dialog.dismiss();
                if (onNegative != null) onNegative.run();
            });
            btnRow.addView(btnNeg);
        }

        int primaryText = isDestructive ? COLOR_DANGER : accent;
        TextView btnPos = createTextButton(context, positiveLabel, primaryText);
        LinearLayout.LayoutParams posLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (negativeLabel != null && !negativeLabel.isEmpty()) {
            posLp.setMarginStart(dp(context, 4));
        }
        btnPos.setLayoutParams(posLp);
        btnPos.setOnClickListener(v -> {
            dialog.dismiss();
            if (onPositive != null) onPositive.run();
        });
        btnRow.addView(btnPos);

        card.addView(btnRow);
        dialog.show();
    }

    /**
     * Minimal flat single-choice / action-sheet dialog with theme-colored selected text & tick.
     */
    public static void showSingleChoiceDialog(final Context context,
                                              String title,
                                              final String[] items,
                                              final int selectedIndex,
                                              final ItemClickCallback callback) {
        if (!isContextValid(context) || items == null || items.length == 0) return;
        final int accent = AccentColorHelper.getAccentColor(context);
        LinearLayout card = createDialogCard(context);

        addHeader(context, card, title, null);

        final Dialog dialog = createBaseDialog(context, card, true);

        ListView listView = new ListView(context);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(new ColorDrawable(Color.TRANSPARENT));

        int maxHeight = items.length > 7 ? dp(context, 336) : ViewGroup.LayoutParams.WRAP_CONTENT;
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, maxHeight);
        listLp.topMargin = dp(context, 10);
        listView.setLayoutParams(listLp);

        listView.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return items.length;
            }

            @Override
            public Object getItem(int position) {
                return items[position];
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                boolean isSelected = (position == selectedIndex);
                String text = items[position];
                boolean isDestructiveItem = text != null && text.toLowerCase(Locale.ROOT).contains("delete");

                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(context, 4), dp(context, 13), dp(context, 4), dp(context, 13));
                row.setBackground(createFlatRipple(context, dp(context, 8)));

                TextView label = new TextView(context);
                label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                label.setText(text);
                label.setTextSize(15f);
                if (isDestructiveItem) {
                    label.setTextColor(COLOR_DANGER);
                    label.setTypeface(null, Typeface.BOLD);
                } else {
                    label.setTextColor(isSelected ? accent : COLOR_TEXT_PRIMARY);
                    label.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
                }
                row.addView(label);

                if (isSelected) {
                    ImageView check = new ImageView(context);
                    int size = dp(context, 18);
                    check.setLayoutParams(new LinearLayout.LayoutParams(size, size));
                    check.setImageResource(R.drawable.ic_check_simple);
                    ImageViewCompat.setImageTintList(check, ColorStateList.valueOf(accent));
                    row.addView(check);
                }

                return row;
            }
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            dialog.dismiss();
            if (callback != null) {
                callback.onItemSelected(position);
            }
        });
        card.addView(listView);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 8);
        btnRow.setLayoutParams(rowLp);

        TextView btnCancel = createTextButton(context, "Cancel", accent);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnRow.addView(btnCancel);
        card.addView(btnRow);

        dialog.show();
    }

    /**
     * Minimal custom adapter list dialog (e.g., Accent Color picker).
     */
    public static void showCustomAdapterDialog(Context context,
                                               String title,
                                               ListAdapter adapter,
                                               ItemClickCallback callback) {
        if (!isContextValid(context) || adapter == null) return;
        int accent = AccentColorHelper.getAccentColor(context);
        LinearLayout card = createDialogCard(context);
        addHeader(context, card, title, null);

        final Dialog dialog = createBaseDialog(context, card, true);

        ListView listView = new ListView(context);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = dp(context, 10);
        listView.setLayoutParams(listLp);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            dialog.dismiss();
            if (callback != null) {
                callback.onItemSelected(position);
            }
        });
        card.addView(listView);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 8);
        btnRow.setLayoutParams(rowLp);

        TextView btnCancel = createTextButton(context, "Cancel", accent);
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnRow.addView(btnCancel);
        card.addView(btnRow);

        dialog.show();
    }

    /**
     * Minimal multi-choice dialog (Music Folders, Import from Folder, Select Songs to Add)
     * with flat rows and theme-colored text + simple checkmark ticks.
     */
    public static void showMultiChoiceDialog(final Context context,
                                             String title,
                                             final String[] labels,
                                             final boolean[] checkedItems,
                                             String positiveLabel,
                                             @Nullable String neutralLabel,
                                             @Nullable Runnable onNeutral,
                                             boolean cancelable,
                                             final MultiChoiceCallback onConfirm) {
        if (!isContextValid(context) || labels == null || checkedItems == null) return;
        final int accent = AccentColorHelper.getAccentColor(context);
        LinearLayout card = createDialogCard(context);

        addHeader(context, card, title, null);

        final Dialog dialog = createBaseDialog(context, card, cancelable);

        ListView listView = new ListView(context);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(new ColorDrawable(Color.TRANSPARENT));

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int maxListHeight = Math.min((int) (dm.heightPixels * 0.50f), dp(context, 340));
        int listHeight = labels.length > 5 ? maxListHeight : ViewGroup.LayoutParams.WRAP_CONTENT;
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listHeight);
        listLp.topMargin = dp(context, 10);
        listView.setLayoutParams(listLp);

        final BaseAdapter multiAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return labels.length;
            }

            @Override
            public Object getItem(int position) {
                return labels[position];
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                boolean isChecked = checkedItems[position];
                String raw = labels[position] != null ? labels[position] : "";
                String primaryText = raw;
                String secondaryText = null;
                int nl = raw.indexOf('\n');
                if (nl >= 0) {
                    primaryText = raw.substring(0, nl);
                    secondaryText = raw.substring(nl + 1);
                }

                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(context, 4), dp(context, 11), dp(context, 4), dp(context, 11));
                row.setBackground(createFlatRipple(context, dp(context, 8)));

                LinearLayout textCol = new LinearLayout(context);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView txtPrimary = new TextView(context);
                txtPrimary.setText(primaryText);
                txtPrimary.setTextColor(isChecked ? accent : COLOR_TEXT_PRIMARY);
                txtPrimary.setTextSize(14.5f);
                txtPrimary.setTypeface(null, isChecked ? Typeface.BOLD : Typeface.NORMAL);
                txtPrimary.setSingleLine(true);
                txtPrimary.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(txtPrimary);

                if (secondaryText != null && !secondaryText.isEmpty()) {
                    TextView txtSecondary = new TextView(context);
                    txtSecondary.setText(secondaryText);
                    txtSecondary.setTextColor(COLOR_TEXT_MUTED);
                    txtSecondary.setTextSize(12f);
                    txtSecondary.setSingleLine(true);
                    txtSecondary.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                    textCol.addView(txtSecondary);
                }

                row.addView(textCol);

                ImageView check = new ImageView(context);
                int iconSize = dp(context, 18);
                LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                checkLp.setMarginStart(dp(context, 10));
                check.setLayoutParams(checkLp);
                if (isChecked) {
                    check.setImageResource(R.drawable.ic_check_simple);
                    ImageViewCompat.setImageTintList(check, ColorStateList.valueOf(accent));
                    check.setAlpha(1f);
                } else {
                    check.setImageResource(R.drawable.ic_check_circle_outline);
                    ImageViewCompat.setImageTintList(check, ColorStateList.valueOf(Color.parseColor("#454C5C")));
                    check.setAlpha(0.75f);
                }
                row.addView(check);

                return row;
            }
        };

        listView.setAdapter(multiAdapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            checkedItems[position] = !checkedItems[position];
            multiAdapter.notifyDataSetChanged();
        });
        card.addView(listView);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 12);
        btnRow.setLayoutParams(rowLp);

        if (neutralLabel != null && onNeutral != null) {
            TextView btnNeutral = createTextButton(context, neutralLabel, COLOR_TEXT_SECONDARY);
            btnNeutral.setOnClickListener(v -> {
                dialog.dismiss();
                onNeutral.run();
            });
            btnRow.addView(btnNeutral);

            View spacer = new View(context);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            btnRow.addView(spacer);
        }

        if (cancelable) {
            TextView btnCancel = createTextButton(context, "Cancel", accent);
            btnCancel.setOnClickListener(v -> dialog.dismiss());
            btnRow.addView(btnCancel);
        }

        TextView btnConfirm = createTextButton(context, positiveLabel, accent);
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (cancelable) {
            confirmLp.setMarginStart(dp(context, 4));
        }
        btnConfirm.setLayoutParams(confirmLp);
        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            if (onConfirm != null) {
                onConfirm.onConfirmed(checkedItems);
            }
        });
        btnRow.addView(btnConfirm);

        card.addView(btnRow);
        dialog.show();
    }
}
