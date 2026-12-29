package tw.nekomimi.nekogram.hihigram;

/**
 * Preference keys for the Hihigram P0/P1 feature suite.
 * All values live in {@link HihigramPrefs} (the shared nkmrcfg file) and use
 * the Hihigram prefix to stay clear of NaConfig/NekoConfig/ExteraConfig keys.
 */
public final class HihigramFeatureKeys {
    private HihigramFeatureKeys() {
    }

    // P0-1 Declutter / hidden monetization UI
    public static final String HIDE_PREMIUM_SETTINGS_ROW = "HihigramHidePremiumSettingsRow";
    public static final String HIDE_STARS_SETTINGS_ROW = "HihigramHideStarsSettingsRow";
    public static final String HIDE_WALLET_SETTINGS_ROW = "HihigramHideWalletSettingsRow";
    public static final String HIDE_BUSINESS_SETTINGS_ROW = "HihigramHideBusinessSettingsRow";
    public static final String HIDE_SEND_GIFT_SETTINGS_ROW = "HihigramHideSendGiftSettingsRow";
    public static final String HIDE_HELP_SETTINGS_ROW = "HihigramHideHelpSettingsRow";
    public static final String HIDE_DRAWER_PREMIUM_ROW = "HihigramHideDrawerPremiumRow";
    public static final String HIDE_GIFT_BUTTON = "HihigramHideGiftButton";
    public static final String HIDE_GIFT_CARDS = "HihigramHideGiftCards";
    public static final String HIDE_GIVEAWAY = "HihigramHideGiveaway";
    public static final String HIDE_TRANSFER_BUTTON = "HihigramHideTransferButton";
    public static final String HIDE_STAR_RATING = "HihigramHideStarRating";
    public static final String HIDE_STAR_REACTIONS = "HihigramHideStarReactions";
    public static final String HIDE_PROFILE_GIFTS = "HihigramHideProfileGifts";
    public static final String HIDE_PROFILE_PREMIUM_BADGE = "HihigramHideProfilePremiumBadge";
    public static final String HIDE_PROFILE_MUSIC = "HihigramHideProfileMusic";
    public static final String HIDE_PROFILE_BUSINESS = "HihigramHideProfileBusiness";
    public static final String HIDE_PROFILE_BALANCE = "HihigramHideProfileBalance";
    public static final String HIDE_PROFILE_STARS = "HihigramHideProfileStars";
    public static final String HIDE_PROFILE_SEND_MONEY = "HihigramHideProfileSendMoney";
    public static final String HIDE_ACTION_LIVE_STREAM = "HihigramHideActionLiveStream";
    public static final String HIDE_ACTION_ARCHIVED_STORIES = "HihigramHideActionArchivedStories";
    public static final String HIDE_ACTION_SEND_GIFT = "HihigramHideActionSendGift";
    public static final String HIDE_ACTION_BOOST = "HihigramHideActionBoost";
    public static final String HIDE_ACTION_ADD_SHORTCUT = "HihigramHideActionAddShortcut";
    public static final String HIDE_ACTION_REPORT = "HihigramHideActionReport";
    public static final String HIDE_ACTION_CLEAR_HISTORY = "HihigramHideActionClearHistory";
    public static final String HIDE_GREETING_BUTTON = "HihigramHideGreetingButton";
    public static final String HIDE_ARTICLES_EDITOR = "HihigramHideArticlesEditor";
    public static final String HIDE_TODO_BUTTON = "HihigramHideTodoButton";
    public static final String HIDE_TELEGRAM_AI_BUTTON = "HihigramHideTelegramAiButton";
    public static final String HIDE_EMOJI_SEARCH = "HihigramHideEmojiSearch";
    public static final String HIDE_PREMIUM_EMOJI_KEYBOARD = "HihigramHidePremiumEmojiKeyboard";
    public static final String HIDE_PREMIUM_EMOJI_RECENTS = "HihigramHidePremiumEmojiRecents";
    public static final String HIDE_PREMIUM_EMOJI_SEARCH = "HihigramHidePremiumEmojiSearch";
    public static final String HIDE_PREMIUM_EMOJI_SUGGESTIONS = "HihigramHidePremiumEmojiSuggestions";

    // P0-2 Action bar & menu editor
    public static final String MENU_EDITOR_COMPACT = "HihigramMenuEditorCompact";
    public static final String MENU_EDITOR_HAPTIC = "HihigramMenuEditorHaptic";
    public static final String HIDDEN_CHAT_ACTION_ITEMS = "HihigramHiddenChatActionItems";
    public static final String HIDDEN_MESSAGE_MENU_ITEMS = "HihigramHiddenMessageMenuItems";
    public static final String HIDDEN_MEDIA_VIEWER_ITEMS = "HihigramHiddenMediaViewerItems";
    public static final String HIDDEN_DIALOG_MENU_ITEMS = "HihigramHiddenDialogMenuItems";
    public static final String MENU_EDITOR_JSON = "HihigramMenuEditorJson";

    // P0-3 Reading checkpoints & bookmarks 2.0
    public static final String BOOKMARKS_LIMIT = "HihigramBookmarksPerChatLimit";
    public static final String READING_CHECKPOINTS_ENABLED = "HihigramReadingCheckpointsEnabled";
    public static final String READING_CHECKPOINT_PROMPT = "HihigramReadingCheckpointPrompt";

    // P0-4 Link cleaner / tracking strip / ad rules
    public static final String LINK_CLEANER_ENABLED = "HihigramLinkCleanerEnabled";
    public static final String LINK_CLEANER_ON_OPEN = "HihigramLinkCleanerOnOpen";
    public static final String LINK_CLEANER_ON_PASTE = "HihigramLinkCleanerOnPaste";
    public static final String LINK_CLEANER_RESOLVE_SHORT = "HihigramLinkCleanerResolveShort";
    public static final String LINK_CLEANER_BLOCK_ADS = "HihigramLinkCleanerBlockAds";
    public static final String LINK_CLEANER_LOG = "HihigramLinkCleanerLog";
    public static final String LINK_CLEANER_CUSTOM_RULES = "HihigramLinkCleanerCustomRules";

    // P0-5 AI Hub
    public static final String AI_MULTI_KEY_ENABLED = "HihigramAiMultiKeyEnabled";
    public static final String AI_KEY_ROTATION_MODE = "HihigramAiKeyRotationMode";
    public static final String AI_EXTRA_KEYS = "HihigramAiExtraKeys";
    public static final String AI_API_FORMAT = "HihigramAiApiFormat";
    public static final String AI_PROXY_URL = "HihigramAiProxyUrl";
    public static final String AI_STREAMING = "HihigramAiStreaming";
    public static final String AI_INSERT_AS_QUOTE = "HihigramAiInsertAsQuote";
    public static final String AI_SAVE_HISTORY = "HihigramAiSaveHistory";
    public static final String AI_TRANSLATION_PROMPT = "HihigramAiTranslationPrompt";
    public static final String AI_MCP_ENABLED = "HihigramAiMcpEnabled";
    public static final String AI_MCP_SERVERS = "HihigramAiMcpServers";
    public static final String AI_STT_POSTPROCESS = "HihigramAiSttPostprocess";
    public static final String AI_STT_POSTPROCESS_PROMPT = "HihigramAiSttPostprocessPrompt";

    // P0-6 Send & display UX
    public static final String CONFIRM_STICKER = "HihigramConfirmSticker";
    public static final String CONFIRM_GIF = "HihigramConfirmGif";
    public static final String CONFIRM_VIDEO = "HihigramConfirmVideo";
    public static final String CONFIRM_VOICE = "HihigramConfirmVoiceExtra";
    public static final String AUTO_INSERT_GIF_CAPTION = "HihigramAutoInsertGifCaption";
    public static final String AUTO_REPLACE_REPEAT = "HihigramAutoReplaceRepeat";
    public static final String AUTO_REPLACE_REPEAT_THRESHOLD = "HihigramAutoReplaceRepeatThreshold";
    public static final String AUTO_SPLIT_ENABLED = "HihigramAutoSplitEnabled";
    public static final String AUTO_SPLIT_LENGTH = "HihigramAutoSplitLength";
    public static final String ADD_COMMA_AFTER_MENTION = "HihigramAddCommaAfterMention";
    public static final String KEEP_FORMATTING_ON_SEND = "HihigramKeepFormattingOnSend";
    public static final String SHOW_VOTE_COUNT = "HihigramShowVoteCountBeforeVote";
    public static final String SHOW_POLL_RESULTS = "HihigramShowPollResultsBeforeVoting";
    public static final String SHOW_RECENT_ONLINE = "HihigramShowRecentOnlineStatus";
    public static final String SHOW_SERVICES_TIME = "HihigramShowServicesTime";
    public static final String SHOW_MEDIA_FILE_SIZE = "HihigramShowMediaFileSize";
    public static final String AUTO_QUOTE_REPLIES = "HihigramAutoQuoteReplies";

    // P0-7 Privacy & Lock Center
    public static final String SCREEN_PRIVACY_ENABLED = "HihigramScreenPrivacyEnabled";
    public static final String SCREEN_PRIVACY_CHATS = "HihigramScreenPrivacyChats";
    public static final String SCREEN_PRIVACY_SETTINGS = "HihigramScreenPrivacySettings";
    public static final String SCREEN_PRIVACY_MEDIA = "HihigramScreenPrivacyMedia";
    public static final String SCREEN_PRIVACY_ALL = "HihigramScreenPrivacyAll";
    public static final String HIDE_ARCHIVE_FROM_CHATS = "HihigramHideArchiveFromChats";
    public static final String BIOMETRIC_GATE_ENABLED = "HihigramBiometricGateEnabled";
    public static final String BIOMETRIC_FOR_SETTINGS = "HihigramBiometricForSettings";
    public static final String BIOMETRIC_FOR_ARCHIVE = "HihigramBiometricForArchive";
    public static final String BIOMETRIC_FOR_SECRET_CHATS = "HihigramBiometricForSecretChats";
    public static final String BIOMETRIC_FOR_CALLS_LOG = "HihigramBiometricForCallsLog";
    public static final String HIDDEN_CHATS = "HihigramHiddenChats";
    public static final String LOCKED_CHATS = "HihigramLockedChats";
    public static final String FORCE_HIDE_LOCK_SCREEN_POPUP = "HihigramForceHideLockScreenPopup";
    public static final String ASK_PIN_BEFORE_DELETE = "HihigramAskPinBeforeDelete";

    // P1-1 Message Filters 2.0
    public static final String MESSAGE_FILTERS_ENABLED = "HihigramMessageFiltersEnabled";
    public static final String MESSAGE_FILTER_RULES = "HihigramMessageFilterRules";
    public static final String MESSAGE_FILTER_HIDE_MODE = "HihigramMessageFilterHideMode";
    public static final String MESSAGE_FILTER_TRANSLIT = "HihigramMessageFilterTranslit";
    public static final String MESSAGE_FILTER_ZALGO = "HihigramMessageFilterZalgo";
    public static final String REVEAL_SPOILERS = "HihigramRevealSpoilersOption";
    public static final String SHOW_MESSAGE_TIME_SECONDS = "HihigramShowMessageTimeSeconds";
    public static final String LOCAL_EDIT_HISTORY = "HihigramLocalEditHistory";

    // P1-3 Vault
    public static final String VAULT_ENABLED = "HihigramVaultEnabled";
    public static final String VAULT_CAPTURE_DELETED = "HihigramVaultCaptureDeleted";
    public static final String VAULT_CAPTURE_EDITED = "HihigramVaultCaptureEdited";
    public static final String VAULT_CAPTURE_MEDIA = "HihigramVaultCaptureMedia";
    public static final String VAULT_LOCK_ON_OPEN = "HihigramVaultLockOnOpen";
    public static final String VAULT_AUTO_LOCK_MINUTES = "HihigramVaultAutoLockMinutes";

    // P1-4 Pinned emojis / hashtags / recent stickers
    public static final String PINNED_EMOJIS_ENABLED = "HihigramPinnedEmojisEnabled";
    public static final String PINNED_EMOJIS_LIST = "HihigramPinnedEmojisList";
    public static final String PINNED_HASHTAGS_ENABLED = "HihigramPinnedHashtagsEnabled";
    public static final String PINNED_HASHTAGS_LIST = "HihigramPinnedHashtagsList";
    public static final String HIDE_RECENT_EMOJIS = "HihigramHideRecentEmojis";
    public static final String UNLIMITED_RECENT_STICKERS = "HihigramUnlimitedRecentStickers";
    public static final String REMOVE_FAV_FROM_RECENT_STICKERS = "HihigramRemoveFavFromRecentStickers";

    // P1-5 Speech offline / TTS / AI postprocess
    public static final String MESSAGE_TTS_ENABLED = "HihigramMessageTtsEnabled";
    public static final String TTS_ENGINE_MODE = "HihigramTtsEngineMode";
    public static final String TTS_RATE = "HihigramTtsRate";
    public static final String OFFLINE_STT_ENABLED = "HihigramOfflineSttEnabled";
    public static final String SYSTEM_STT_ENABLED = "HihigramSystemSttEnabled";
    public static final String STT_LANGUAGE = "HihigramSttLanguage";

    // P1-6 Admin / inline bot rules / external sticker cache
    public static final String DELETE_MESSAGES_ON_MEMBER_REMOVE = "HihigramDeleteMessagesOnMemberRemove";
    public static final String QUICK_ADMIN_SHORTCUTS = "HihigramQuickAdminShortcuts";
    public static final String INLINE_BOT_RULES_ENABLED = "HihigramInlineBotRulesEnabled";
    public static final String INLINE_BOT_BLOCK_LIST = "HihigramInlineBotBlockList";
    public static final String INLINE_BOT_ALLOW_LIST = "HihigramInlineBotAllowList";
    public static final String EXTERNAL_STICKER_CACHE_ENABLED = "HihigramExternalStickerCacheEnabled";
    public static final String EXTERNAL_STICKER_CACHE_SIZE_MB = "HihigramExternalStickerCacheSizeMb";

    // P1-7 Media privacy
    public static final String KEEP_DISAPPEARING_MEDIA = "HihigramKeepDisappearingMedia";
    public static final String SECRET_MEDIA_SAVE = "HihigramSecretMediaSave";
    public static final String ALWAYS_SAVE_MEDIA = "HihigramAlwaysSaveMedia";

    // P1-8 Per-chat wallpaper / Saved Messages chat
    public static final String PER_CHAT_WALLPAPER_ENABLED = "HihigramPerChatWallpaperEnabled";
    public static final String CUSTOM_WALLPAPER_URI = "HihigramCustomWallpaperUri";
    public static final String CUSTOM_WALLPAPER_VIDEO_URI = "HihigramCustomWallpaperVideoUri";
    public static final String CUSTOM_WALLPAPER_DIM = "HihigramCustomWallpaperDim";
    public static final String SAVED_MESSAGES_CUSTOM_CHAT = "HihigramSavedMessagesCustomChat";

    // P1-9 Camera 2.0
    public static final String CAMERA_PREFER_ORIGINAL = "HihigramCameraPreferOriginal";
    public static final String CAMERA_HIDE_TILE = "HihigramCameraHideTile";
    public static final String CAMERA_SYSTEM_PHOTO_PICKER = "HihigramCameraSystemPhotoPicker";
    public static final String CAMERA_IN_VIDEO_MESSAGES = "HihigramCameraInVideoMessages";
    public static final String CAMERA_FLASH_MODE = "HihigramCameraFlashMode";
    public static final String CAMERA_GRID_ENABLED = "HihigramCameraGridEnabled";

    // P1-10 PiP & playback / chat UX
    public static final String SWIPE_TO_PIP = "HihigramSwipeToPip";
    public static final String PAUSE_ON_MINIMIZE_VOICE = "HihigramPauseOnMinimizeVoice";
    public static final String PAUSE_ON_MINIMIZE_ROUND = "HihigramPauseOnMinimizeRound";
    public static final String KEEP_ATTACH_BUTTON = "HihigramKeepAttachButton";
    public static final String HIDE_CHANNEL_SEARCH_BUTTON = "HihigramHideChannelSearchButton";
    public static final String HIDE_CHANNEL_CALL_BUTTON = "HihigramHideChannelCallButton";
    public static final String HIDE_CHANNEL_MONEY_BUTTON = "HihigramHideChannelMoneyButton";
    public static final String DOUBLE_TAP_SEEK_SECONDS = "HihigramDoubleTapSeekSeconds";
    public static final String VOICE_AUTOPLAY_NEXT = "HihigramVoiceAutoplayNext";
    public static final String HDR_PHOTOS = "HihigramHdrPhotos";

    // P1-12 Communities / stories / mentions / non-contacts
    public static final String HIDE_COMMUNITIES_MODE = "HihigramHideCommunitiesMode";
    public static final String HIDE_ARCHIVED_STORIES = "HihigramHideArchivedStories";
    public static final String ARCHIVE_STORIES_AUTO = "HihigramArchiveStoriesAuto";
    public static final String IGNORE_MENTIONS = "HihigramIgnoreMentions";
    public static final String SILENCE_NON_CONTACTS = "HihigramSilenceNonContacts";

    // Shared internal/state keys
    public static final String VERSION_SEEN = "HihigramToolsVersionSeen";
    public static final String AI_KEY_ROTATION_INDEX = "HihigramAiKeyRotationIndex";
}
