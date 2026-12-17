package com.meda.tuner;

/**
 * In-app UI strings. The UI is drawn on a Canvas and the language is switched at runtime from
 * a button, so strings live here instead of res/values-xx. Pure Java (no android.*).
 *
 * Format args: %1$s = string letter (E, A, D, G, B, e), %2$s = string number (6..1),
 * %3$s = note with octave (E2...).
 */
public final class I18n {

    public static final int TITLE = 0, SUBTITLE = 1, LOW = 2, HIGH = 3, CENTS = 4,
            STRING_INFO = 5, WAITING = 6, IDLE_AUTO = 7, IDLE_PICK = 8, IDLE_MANUAL = 9,
            IN_TUNE = 10, FLAT = 11, SHARP = 12, TIGHTEN = 13, LOOSEN = 14,
            NEED_MIC = 15, ALLOW_MIC = 16, OPEN_SETTINGS = 17, MIC_BUSY = 18, RETRY = 19,
            REC_STOPPED = 20, MIC_FAIL = 21, STARTUP_FAIL = 22, LANGUAGE = 23;
    static final int COUNT = 24;

    /** Language code (stored in prefs), short badge, native name, strings. */
    public static final String[] CODES = {"en", "zh-TW", "zh-CN", "ja", "ko", "es", "fr", "de", "pt", "it", "ru"};
    public static final String[] BADGE = {"EN", "繁", "简", "日", "한", "ES", "FR", "DE", "PT", "IT", "RU"};
    public static final String[] NATIVE = {"English", "繁體中文", "简体中文", "日本語", "한국어",
            "Español", "Français", "Deutsch", "Português", "Italiano", "Русский"};

    static final String[][] S = {
        { // en
            "Tuner", "Standard E A D G B E", "Low", "High", "cents",
            "String %2$s · %3$s", "Waiting for sound…", "Pluck any open string",
            "Tap a peg to choose a string", "Pluck string %2$s (%1$s)",
            "In tune ✓", "Too low ↑  Tighten the %1$s peg", "Too high ↓  Loosen the %1$s peg",
            "Tighten", "Loosen",
            "Microphone access is needed to hear pitch", "Allow microphone", "Open settings",
            "Microphone unavailable (another app may be using it)", "Retry",
            "Recording stopped", "Couldn't start the microphone", "Something went wrong at startup:",
            "Language"
        },
        { // zh-TW
            "調音", "標準 E A D G B E", "低", "高", "音分",
            "第 %2$s 弦 · %3$s", "等待聲音…", "撥任一根空弦，自動辨識",
            "點選下方旋鈕選擇要調的弦", "撥第 %2$s 弦（%1$s）",
            "準了 ✓", "偏低 ↑  把 %1$s 弦旋鈕轉緊", "偏高 ↓  把 %1$s 弦旋鈕放鬆",
            "轉緊", "放鬆",
            "需要麥克風權限才能聽音高", "允許麥克風", "前往設定開啟",
            "麥克風無法使用（可能被其他 App 佔用）", "重試",
            "錄音中斷", "無法啟動麥克風", "啟動時發生問題：",
            "語言"
        },
        { // zh-CN
            "调音", "标准 E A D G B E", "低", "高", "音分",
            "第 %2$s 弦 · %3$s", "等待声音…", "拨任一根空弦，自动识别",
            "点选下方旋钮选择要调的弦", "拨第 %2$s 弦（%1$s）",
            "准了 ✓", "偏低 ↑  把 %1$s 弦旋钮拧紧", "偏高 ↓  把 %1$s 弦旋钮放松",
            "拧紧", "放松",
            "需要麦克风权限才能听音高", "允许麦克风", "前往设置开启",
            "麦克风无法使用（可能被其他应用占用）", "重试",
            "录音中断", "无法启动麦克风", "启动时发生问题：",
            "语言"
        },
        { // ja
            "チューナー", "レギュラー E A D G B E", "低", "高", "セント",
            "%2$s弦 · %3$s", "音を待っています…", "開放弦を弾くと自動で認識します",
            "下のペグをタップして弦を選択", "%2$s弦（%1$s）を弾いてください",
            "ぴったり ✓", "低い ↑  %1$s弦のペグを締める", "高い ↓  %1$s弦のペグを緩める",
            "締める", "緩める",
            "音程を聴くにはマイクの許可が必要です", "マイクを許可", "設定を開く",
            "マイクを使用できません（他のアプリが使用中の可能性）", "再試行",
            "録音が中断されました", "マイクを起動できません", "起動時に問題が発生しました：",
            "言語"
        },
        { // ko
            "튜너", "표준 E A D G B E", "낮음", "높음", "센트",
            "%2$s번 줄 · %3$s", "소리를 기다리는 중…", "아무 개방현이나 튕기면 자동 인식",
            "아래 페그를 눌러 줄을 선택하세요", "%2$s번 줄(%1$s)을 튕기세요",
            "정확해요 ✓", "낮음 ↑  %1$s 줄 페그를 조이세요", "높음 ↓  %1$s 줄 페그를 푸세요",
            "조이기", "풀기",
            "음높이를 들으려면 마이크 권한이 필요합니다", "마이크 허용", "설정 열기",
            "마이크를 사용할 수 없습니다 (다른 앱이 사용 중일 수 있음)", "다시 시도",
            "녹음이 중단되었습니다", "마이크를 시작할 수 없습니다", "시작 중 문제가 발생했습니다:",
            "언어"
        },
        { // es
            "Afinador", "Estándar E A D G B E", "Bajo", "Alto", "cents",
            "Cuerda %2$s · %3$s", "Esperando sonido…", "Toca cualquier cuerda al aire",
            "Toca una clavija para elegir la cuerda", "Toca la cuerda %2$s (%1$s)",
            "Afinada ✓", "Muy bajo ↑  Aprieta la clavija %1$s", "Muy alto ↓  Afloja la clavija %1$s",
            "Apretar", "Aflojar",
            "Se necesita el micrófono para oír la nota", "Permitir micrófono", "Abrir ajustes",
            "Micrófono no disponible (quizá lo usa otra app)", "Reintentar",
            "Grabación interrumpida", "No se pudo iniciar el micrófono", "Error al iniciar:",
            "Idioma"
        },
        { // fr
            "Accordeur", "Standard E A D G B E", "Grave", "Aigu", "cents",
            "Corde %2$s · %3$s", "En attente d'un son…", "Pincez une corde à vide",
            "Touchez une mécanique pour choisir la corde", "Pincez la corde %2$s (%1$s)",
            "Accordé ✓", "Trop bas ↑  Serrez la mécanique %1$s", "Trop haut ↓  Desserrez la mécanique %1$s",
            "Serrer", "Desserrer",
            "Le micro est nécessaire pour entendre la note", "Autoriser le micro", "Ouvrir les réglages",
            "Micro indisponible (une autre app l'utilise peut-être)", "Réessayer",
            "Enregistrement interrompu", "Impossible de démarrer le micro", "Problème au démarrage :",
            "Langue"
        },
        { // de
            "Stimmgerät", "Standard E A D G B E", "Tief", "Hoch", "Cent",
            "Saite %2$s · %3$s", "Warte auf Ton…", "Zupfe eine beliebige leere Saite",
            "Tippe auf eine Mechanik, um die Saite zu wählen", "Zupfe Saite %2$s (%1$s)",
            "Gestimmt ✓", "Zu tief ↑  %1$s-Mechanik anziehen", "Zu hoch ↓  %1$s-Mechanik lockern",
            "Anziehen", "Lockern",
            "Mikrofonzugriff wird benötigt, um Töne zu hören", "Mikrofon erlauben", "Einstellungen öffnen",
            "Mikrofon nicht verfügbar (evtl. von anderer App belegt)", "Erneut versuchen",
            "Aufnahme unterbrochen", "Mikrofon konnte nicht starten", "Fehler beim Start:",
            "Sprache"
        },
        { // pt
            "Afinador", "Padrão E A D G B E", "Grave", "Agudo", "cents",
            "Corda %2$s · %3$s", "Aguardando som…", "Toque qualquer corda solta",
            "Toque numa tarraxa para escolher a corda", "Toque a corda %2$s (%1$s)",
            "Afinada ✓", "Baixo ↑  Aperte a tarraxa %1$s", "Alto ↓  Afrouxe a tarraxa %1$s",
            "Apertar", "Afrouxar",
            "É preciso o microfone para ouvir a nota", "Permitir microfone", "Abrir configurações",
            "Microfone indisponível (outro app pode estar usando)", "Tentar de novo",
            "Gravação interrompida", "Não foi possível iniciar o microfone", "Erro ao iniciar:",
            "Idioma"
        },
        { // it
            "Accordatore", "Standard E A D G B E", "Basso", "Alto", "cent",
            "Corda %2$s · %3$s", "In attesa di un suono…", "Pizzica una qualsiasi corda a vuoto",
            "Tocca una meccanica per scegliere la corda", "Pizzica la corda %2$s (%1$s)",
            "Accordata ✓", "Troppo bassa ↑  Stringi la meccanica %1$s", "Troppo alta ↓  Allenta la meccanica %1$s",
            "Stringi", "Allenta",
            "Serve il microfono per sentire la nota", "Consenti microfono", "Apri impostazioni",
            "Microfono non disponibile (forse in uso da un'altra app)", "Riprova",
            "Registrazione interrotta", "Impossibile avviare il microfono", "Errore all'avvio:",
            "Lingua"
        },
        { // ru
            "Тюнер", "Стандарт E A D G B E", "Низко", "Высоко", "центов",
            "Струна %2$s · %3$s", "Жду звук…", "Дёрните любую открытую струну",
            "Нажмите на колок, чтобы выбрать струну", "Дёрните струну %2$s (%1$s)",
            "Настроено ✓", "Низко ↑  Подтяните колок %1$s", "Высоко ↓  Ослабьте колок %1$s",
            "Подтянуть", "Ослабить",
            "Нужен доступ к микрофону, чтобы слышать ноту", "Разрешить микрофон", "Открыть настройки",
            "Микрофон недоступен (возможно, занят другим приложением)", "Повторить",
            "Запись прервана", "Не удалось запустить микрофон", "Ошибка при запуске:",
            "Язык"
        },
    };

    static final String[] LETTER = {"E", "A", "D", "G", "B", "e"};
    static final String[] NUM = {"6", "5", "4", "3", "2", "1"};
    static final String[] NOTE = {"E2", "A2", "D3", "G3", "B3", "E4"};

    private static int lang = 0;

    public static int lang() { return lang; }
    public static void setLang(int i) { if (i >= 0 && i < CODES.length) lang = i; }

    public static int indexOf(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return i;
        return 0;
    }

    public static String t(int key) { return S[lang][key]; }

    /** Format a string-related message for string index s (0 = low E ... 5 = high e). */
    public static String t(int key, int s) {
        return String.format(java.util.Locale.ROOT, S[lang][key],
                LETTER[s], NUM[s], NOTE[s]);
    }
}
