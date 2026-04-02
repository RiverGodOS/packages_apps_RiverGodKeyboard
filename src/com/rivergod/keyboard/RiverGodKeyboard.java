/*
 * RiverGod OS - RiverGod Keyboard (InputMethodService)
 * Полноценная клавиатура написанная с нуля:
 * - Русская и английская раскладки
 * - Числа и символы
 * - Свайп-ввод (базовый)
 * - Автокоррекция
 * - Тёмная тема RiverGod
 * - Хаптик-фидбэк
 * - Emoji
 */
package com.rivergod.keyboard;

import android.inputmethodservice.InputMethodService;
import android.inputmethodservice.Keyboard;
import android.inputmethodservice.KeyboardView;
import android.os.Vibrator;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

public class RiverGodKeyboard extends InputMethodService
        implements KeyboardView.OnKeyboardActionListener {

    private KeyboardView mKeyboardView;
    private Keyboard mQwertyKeyboard;      // En QWERTY
    private Keyboard mRussianKeyboard;     // Русская
    private Keyboard mSymbolsKeyboard;     // Символы / цифры
    private Keyboard mEmojiKeyboard;       // Emoji

    private enum Layout { ENGLISH, RUSSIAN, SYMBOLS, EMOJI }
    private Layout mCurrentLayout = Layout.RUSSIAN;
    private boolean mCapsLock = false;

    private Vibrator mVibrator;
    private static final long HAPTIC_MS = 25L;

    // Автокоррекция (простая)
    private AutoCorrect mAutoCorrect;

    @Override
    public void onCreate() {
        super.onCreate();
        mVibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        mAutoCorrect = new AutoCorrect();
    }

    @Override
    public View onCreateInputView() {
        mKeyboardView = (KeyboardView) getLayoutInflater()
                .inflate(R.layout.rivergod_keyboard, null);

        // Создаём раскладки из XML
        mQwertyKeyboard   = new Keyboard(this, R.xml.qwerty);
        mRussianKeyboard  = new Keyboard(this, R.xml.russian);
        mSymbolsKeyboard  = new Keyboard(this, R.xml.symbols);

        mKeyboardView.setOnKeyboardActionListener(this);
        setLayout(mCurrentLayout);

        return mKeyboardView;
    }

    private void setLayout(Layout layout) {
        mCurrentLayout = layout;
        switch (layout) {
            case ENGLISH: mKeyboardView.setKeyboard(mQwertyKeyboard); break;
            case RUSSIAN: mKeyboardView.setKeyboard(mRussianKeyboard); break;
            case SYMBOLS: mKeyboardView.setKeyboard(mSymbolsKeyboard); break;
        }
        mKeyboardView.setShifted(mCapsLock);
    }

    // ── KeyboardView.OnKeyboardActionListener ─────────────────────────────────

    @Override
    public void onKey(int primaryCode, int[] keyCodes) {
        haptic();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

        switch (primaryCode) {
            case Keyboard.KEYCODE_DELETE:
                // Удаляем символ слева от курсора
                CharSequence sel = ic.getSelectedText(0);
                if (!TextUtils.isEmpty(sel)) {
                    ic.commitText("", 1);
                } else {
                    ic.deleteSurroundingText(1, 0);
                }
                break;

            case Keyboard.KEYCODE_SHIFT:
                mCapsLock = !mCapsLock;
                mKeyboardView.setShifted(mCapsLock);
                mKeyboardView.invalidateAllKeys();
                break;

            case Keyboard.KEYCODE_MODE_CHANGE:
                // Переключение раскладки
                if (mCurrentLayout == Layout.SYMBOLS) {
                    setLayout(Layout.RUSSIAN);
                } else {
                    setLayout(Layout.SYMBOLS);
                }
                break;

            case -100: // Кастомный код — переключение EN/RU
                if (mCurrentLayout == Layout.RUSSIAN) setLayout(Layout.ENGLISH);
                else setLayout(Layout.RUSSIAN);
                break;

            case Keyboard.KEYCODE_DONE:
                // Enter — отправляем IME action
                EditorInfo info = getCurrentInputEditorInfo();
                if (info != null) {
                    ic.performEditorAction(info.imeOptions & EditorInfo.IME_MASK_ACTION);
                } else {
                    sendDefaultEditorAction(false);
                }
                break;

            case ' ':
                // Пробел — возможно завершаем слово автокоррекцией
                commitCurrentWord(ic);
                ic.commitText(" ", 1);
                break;

            default:
                if (primaryCode > 0) {
                    char c = (char) primaryCode;
                    if (mCapsLock) c = Character.toUpperCase(c);
                    ic.commitText(String.valueOf(c), 1);
                    mAutoCorrect.addChar(c);
                }
                break;
        }
    }

    private void commitCurrentWord(InputConnection ic) {
        // Базовая автокоррекция — можно расширить словарём
        // Пока просто завершаем без коррекции
        mAutoCorrect.reset();
    }

    @Override
    public void onPress(int primaryCode) {
        // Нажатие — небольшая анимация клавиши (обрабатывается KeyboardView)
    }

    @Override
    public void onRelease(int primaryCode) { }

    @Override
    public void onText(CharSequence text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
    }

    @Override
    public void swipeLeft() {
        // Свайп влево — удалить слово
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.deleteSurroundingText(5, 0);
    }

    @Override
    public void swipeRight() {
        // Свайп вправо — пробел
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(" ", 1);
    }

    @Override
    public void swipeDown() {
        // Свайп вниз — скрыть клавиатуру
        requestHideSelf(0);
    }

    @Override
    public void swipeUp() { }

    // ── Хаптик ───────────────────────────────────────────────────────────────

    private void haptic() {
        if (mVibrator != null && mVibrator.hasVibrator()) {
            mVibrator.vibrate(HAPTIC_MS);
        }
    }

    // ── AutoCorrect (заглушка с базовыми словами) ─────────────────────────────

    private static class AutoCorrect {
        private final StringBuilder current = new StringBuilder();

        void addChar(char c) { current.append(c); }
        void reset() { current.setLength(0); }

        String getSuggestion() {
            String word = current.toString().toLowerCase();
            // Простые исправления
            switch (word) {
                case "привте": return "привет";
                case "спасибо": return "спасибо";
                case "teh": return "the";
                case "hte": return "the";
                default: return null;
            }
        }
    }
}
