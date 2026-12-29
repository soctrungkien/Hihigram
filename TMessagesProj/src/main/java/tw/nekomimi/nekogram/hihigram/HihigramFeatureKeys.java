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

    // P2-1 Appearance, M3 and liquid glass
    public static final String APPEARANCE_M3_LIST_STYLE = "HihigramAppearanceM3ListStyle";
    public static final String APPEARANCE_M3_PLAYER_STYLE = "HihigramAppearanceM3PlayerStyle";
    public static final String APPEARANCE_M3_QR_STYLE = "HihigramAppearanceM3QrStyle";
    public static final String APPEARANCE_PLAYER_STYLE = "HihigramAppearancePlayerStyle";
    public static final String APPEARANCE_PLAYER_CANVAS = "HihigramAppearancePlayerCanvas";
    public static final String APPEARANCE_PLAYER_LYRICS_STYLE = "HihigramAppearancePlayerLyricsStyle";
    public static final String APPEARANCE_LIQUID_GLASS = "HihigramAppearanceLiquidGlass";
    public static final String APPEARANCE_LIQUID_GLASS_ANGLE = "HihigramAppearanceLiquidGlassAngle";
    public static final String APPEARANCE_LIQUID_GLASS_INTENSITY = "HihigramAppearanceLiquidGlassIntensity";
    public static final String APPEARANCE_PROFILE_BUBBLE = "HihigramAppearanceProfileBubble";
    public static final String APPEARANCE_DRAWER_BUBBLE = "HihigramAppearanceDrawerBubble";

    // P2-2 Peer badges
    public static final String PEER_BADGES_ENABLED = "HihigramPeerBadgesEnabled";
    public static final String PEER_BADGES_MASK = "HihigramPeerBadgesMask";
    public static final String PEER_BADGES_SURFACE = "HihigramPeerBadgesSurface";
    public static final String LOCAL_BADGE_ENABLED = "HihigramLocalBadgeEnabled";
    public static final String LOCAL_BADGE_SURFACE = "HihigramLocalBadgeSurface";
    public static final String LOCAL_BADGE_PRESET = "HihigramLocalBadgePreset";
    public static final String LOCAL_BADGE_LABEL = "HihigramLocalBadgeLabel";
    public static final String LOCAL_BADGE_COLOR = "HihigramLocalBadgeColor";
    public static final String LOCAL_BADGE_ALL_PEERS = "HihigramLocalBadgeAllPeers";

    // P2-4 Chat remarks
    public static final String CHAT_REMARKS_ENABLED = "HihigramChatRemarksEnabled";
    public static final String CHAT_REMARKS_MAP = "HihigramChatRemarksMap";

    // P2-5 Local-only overrides
    public static final String LOCAL_PINNED_CHATS = "HihigramLocalPinnedChats";
    public static final String LOCAL_UNLIMITED_FOLDERS = "HihigramLocalUnlimitedFolders";
    public static final String LOCAL_FOLDER_ORDER = "HihigramLocalFolderOrder";
    public static final String LOCAL_FOLDER_TAGS = "HihigramLocalFolderTags";
    public static final String LOCAL_FAVED_STICKERS = "HihigramLocalFavedStickers";
    public static final String LOCAL_PREMIUM_OVERRIDE = "HihigramLocalPremiumOverride";
    public static final String LOCAL_STARS_BALANCE = "HihigramLocalStarsBalance";
    public static final String LOCAL_INLINE_RULES = "HihigramLocalInlineRules";

    // P2-6 AyuSync read state, WAL and kill button
    public static final String AYU_SYNC_ENABLED = "HihigramAyuSyncEnabled";
    public static final String AYU_SYNC_ENDPOINT = "HihigramAyuSyncEndpoint";
    public static final String AYU_SYNC_TOKEN = "HihigramAyuSyncToken";
    public static final String AYU_SYNC_READ_STATE = "HihigramAyuSyncReadState";
    public static final String AYU_SYNC_WAL = "HihigramAyuSyncWal";
    public static final String AYU_SYNC_WAL_MODE = "HihigramAyuSyncWalMode";
    public static final String AYU_SYNC_KILL_BUTTON = "HihigramAyuSyncKillButton";
    public static final String AYU_SYNC_KILL_CONFIRM = "HihigramAyuSyncKillConfirm";
    public static final String AYU_SYNC_LAST_SYNC = "HihigramAyuSyncLastSync";
    public static final String AYU_SYNC_LAST_STATE = "HihigramAyuSyncLastState";

    // P2-7 Call recording
    public static final String CALL_RECORD_ENABLED = "HihigramCallRecordEnabled";
    public static final String CALL_RECORD_MODE = "HihigramCallRecordMode";
    public static final String CALL_RECORD_FORMAT = "HihigramCallRecordFormat";
    public static final String CALL_RECORD_NOTICE = "HihigramCallRecordNotice";
    public static final String CALL_RECORD_KEEP_DAYS = "HihigramCallRecordKeepDays";
    public static final String CALL_RECORD_LAST_PATH = "HihigramCallRecordLastPath";

    // P2-8 Glyph notifications and Quick Settings tile
    public static final String GLYPH_NOTIFICATIONS_ENABLED = "HihigramGlyphNotificationsEnabled";
    public static final String GLYPH_PATTERN = "HihigramGlyphPattern";
    public static final String GLYPH_ACCENT_COLOR = "HihigramGlyphAccentColor";
    public static final String QS_TILE_ENABLED = "HihigramQsTileEnabled";
    public static final String QS_TILE_PROXY = "HihigramQsTileProxy";
    public static final String QS_TILE_GHOST = "HihigramQsTileGhost";
    public static final String QS_TILE_ANONYMOUS = "HihigramQsTileAnonymous";

    // P2-9 Feed 2.0
    public static final String FEED_CATEGORIES = "HihigramFeedCategories";
    public static final String FEED_SOURCE_MODE = "HihigramFeedSourceMode";
    public static final String FEED_UNREAD_BADGE = "HihigramFeedUnreadBadge";
    public static final String FEED_HIDE_MUTED = "HihigramFeedHideMuted";
    public static final String FEED_MIN_FORWARD = "HihigramFeedMinForward";
    public static final String FEED_KEYWORD_FILTER = "HihigramFeedKeywordFilter";
    public static final String FEED_AUTO_MARK_READ = "HihigramFeedAutoMarkRead";

    // P2-10 Export/import and backup hub
    public static final String BACKUP_HUB_PROVIDER = "HihigramBackupHubProvider";
    public static final String BACKUP_HUB_WEBDAV_URL = "HihigramBackupHubWebdavUrl";
    public static final String BACKUP_HUB_WEBDAV_USER = "HihigramBackupHubWebdavUser";
    public static final String BACKUP_HUB_WEBDAV_PASS = "HihigramBackupHubWebdavPass";
    public static final String BACKUP_HUB_SELFHOST_URL = "HihigramBackupHubSelfhostUrl";
    public static final String BACKUP_HUB_API_KEY = "HihigramBackupHubApiKey";
    public static final String BACKUP_HUB_ENCRYPT = "HihigramBackupHubEncrypt";
    public static final String BACKUP_HUB_PASSPHRASE = "HihigramBackupHubPassphrase";
    public static final String BACKUP_HUB_AUTO_INTERVAL = "HihigramBackupHubAutoInterval";
    public static final String BACKUP_HUB_LAST_AT = "HihigramBackupHubLastAt";
    public static final String BACKUP_HUB_VERSIONS = "HihigramBackupHubVersions";
    public static final String BACKUP_HUB_EXPORT_FORMAT = "HihigramBackupHubExportFormat";
    public static final String BACKUP_CHAT_EXPORT_FORMAT = "HihigramBackupChatExportFormat";
    public static final String BACKUP_HUB_SETTINGS_SNAPSHOT = "HihigramBackupHubSettingsSnapshot";

    // P2-11 Utility tools
    public static final String UTIL_DUPLICATE_SCAN = "HihigramUtilDuplicateScan";
    public static final String UTIL_DOWNLOAD_RETENTION_DAYS = "HihigramUtilDownloadRetentionDays";
    public static final String UTIL_BATCH_LEAVE_CONFIRM = "HihigramUtilBatchLeaveConfirm";
    public static final String UTIL_SECURITY_CHECK = "HihigramUtilSecurityCheck";
    public static final String UTIL_QUICKSHARE_SAFE_PATH = "HihigramUtilQuickShareSafePath";
    public static final String UTIL_LAST_SCAN_RESULT = "HihigramUtilLastScanResult";
    public static final String UTIL_LAST_CLEANUP_AT = "HihigramUtilLastCleanupAt";
    public static final String UTIL_CHANNEL_LEAVE_LIST = "HihigramUtilChannelLeaveList";

    // P2-12 Profile and header
    public static final String PROFILE_CUSTOM_APP_TITLE = "HihigramProfileCustomAppTitle";
    public static final String PROFILE_APP_IDENTITY_NAME = "HihigramProfileAppIdentityName";
    public static final String PROFILE_GROUP_CONTACTS_FIRST = "HihigramProfileGroupContactsFirst";
    public static final String PROFILE_ID_DATE_ESTIMATOR = "HihigramProfileIdDateEstimator";
    public static final String PROFILE_OBSERVED_LAST_SEEN = "HihigramProfileObservedLastSeen";
    public static final String PROFILE_LAST_SEEN_SOURCE = "HihigramProfileLastSeenSource";

    // P2-14 System tweaks and translator 2.0
    public static final String SYS_DISABLE_HAPTIC = "HihigramSysDisableHaptic";
    public static final String SYS_DISABLE_NEXT_CHANNEL = "HihigramSysDisableNextChannel";
    public static final String SYS_DISABLE_PREDICTIVE_BACK = "HihigramSysDisablePredictiveBack";
    public static final String SYS_HIDE_UPDATE_APP = "HihigramSysHideUpdateApp";
    public static final String SYS_QUIET_CONTACTS_NAG = "HihigramSysQuietContactsNag";
    public static final String SYS_SUPPRESS_LANGUAGE_POPUP = "HihigramSysSuppressLanguagePopup";
    public static final String SYS_TRANSLATOR_BUBBLE = "HihigramSysTranslatorBubble";
    public static final String SYS_TRANSLATOR_COMPOSE = "HihigramSysTranslatorCompose";
    public static final String SYS_TRANSLATOR_ON_DEVICE = "HihigramSysTranslatorOnDevice";
    public static final String SYS_TRANSLATOR_AUTO_DETECT = "HihigramSysTranslatorAutoDetect";
    public static final String SYS_FORCE_IPV6 = "HihigramSysForceIpv6";
    public static final String SYS_ACTIVE_NOISE_SUPPRESSION = "HihigramSysActiveNoiseSuppression";
    public static final String SYS_ACCENT_NOTIFICATION_COLOR = "HihigramSysAccentNotificationColor";
    public static final String SYS_BRAILLE_SPOILER = "HihigramSysBrailleSpoiler";
    public static final String SYS_OOM_HANDLER = "HihigramSysOomHandler";
    public static final String SYS_BRANDED_SCREENSHOTS = "HihigramSysBrandedScreenshots";
    public static final String SYS_EDGE_TO_EDGE = "HihigramSysEdgeToEdge";
    public static final String SYS_SLOW_NETWORK = "HihigramSysSlowNetwork";

    // P2-15 Miscellaneous micro features
    public static final String MISC_CUSTOM_GREAT = "HihigramMiscCustomGreat";
    public static final String MISC_CUSTOM_POOR = "HihigramMiscCustomPoor";
    public static final String MISC_CUSTOM_CHANNEL_LABEL = "HihigramMiscCustomChannelLabel";
    public static final String MISC_CUSTOM_ARTWORK_API = "HihigramMiscCustomArtworkApi";
    public static final String MISC_CUSTOM_IP_STRATEGY = "HihigramMiscCustomIpStrategy";
    public static final String MISC_FAKE_HIGH_PERFORMANCE = "HihigramMiscFakeHighPerformance";
    public static final String MISC_FORCE_VIDEO_REWIND = "HihigramMiscForceVideoRewind";
    public static final String MISC_OPEN_URL_BOT_WEBVIEW_REGEX = "HihigramMiscOpenUrlBotWebviewRegex";
    public static final String MISC_QUICK_TOGGLE_ANONYMOUS = "HihigramMiscQuickToggleAnonymous";
    public static final String MISC_COMMUNITY_AVATAR_TAP = "HihigramMiscCommunityAvatarTap";
    public static final String MISC_COLORED_ADMIN_TITLE = "HihigramMiscColoredAdminTitle";
    public static final String MISC_DELETED_GIFTS = "HihigramMiscDeletedGifts";

    // New idea 1: unified privacy center
    public static final String PRIVACY_PRESET = "HihigramPrivacyPreset";
    public static final String PRIVACY_BIOMETRIC_UNLOCK = "HihigramPrivacyBiometricUnlock";
    public static final String PRIVACY_PASSPHRASE_VAULT = "HihigramPrivacyPassphraseVault";
    public static final String PRIVACY_PORTABLE_BACKUP = "HihigramPrivacyPortableBackup";
    public static final String PRIVACY_GHOST_LINK = "HihigramPrivacyGhostLink";
    public static final String PRIVACY_SCREENSHOT_GUARD = "HihigramPrivacyScreenshotGuard";
    public static final String PRIVACY_APP_LOCK_TIMEOUT = "HihigramPrivacyAppLockTimeout";

    // New idea 2: Declutter Studio
    public static final String DECLUTTER_MINIMAL_MODE = "HihigramDeclutterMinimalMode";
    public static final String DECLUTTER_HIDE_EXTRA_ADS = "HihigramDeclutterHideExtraAds";
    public static final String DECLUTTER_HIDE_PREMIUM_CLUTTER = "HihigramDeclutterHidePremiumClutter";
    public static final String DECLUTTER_LAST_PRESET = "HihigramDeclutterLastPreset";

    // New idea 3: unified AI Hub
    public static final String AI_PROVIDER = "HihigramAiProvider";
    public static final String AI_MODEL_NAME = "HihigramAiModelName";
    public static final String AI_SUMMARY_PROMPT = "HihigramAiSummaryPrompt";
    public static final String AI_STT_LANGUAGE = "HihigramAiSttLanguage";
    public static final String AI_MCP_TOOLS = "HihigramAiMcpTools";
    public static final String AI_HISTORY_JSON = "HihigramAiHistoryJson";
    public static final String AI_QUOTE_TEMPLATE = "HihigramAiQuoteTemplate";
    public static final String AI_AUTO_SUMMARY = "HihigramAiAutoSummary";

    // New idea 4: Automation Studio
    public static final String AUTOMATION_ENABLED = "HihigramAutomationEnabled";
    public static final String AUTOMATION_RULES = "HihigramAutomationRules";
    public static final String AUTOMATION_DRY_RUN = "HihigramAutomationDryRun";
    public static final String AUTOMATION_LOG = "HihigramAutomationLog";
    public static final String AUTOMATION_MAX_PER_CHAT = "HihigramAutomationMaxPerChat";
    public static final String AUTOMATION_COOLDOWN = "HihigramAutomationCooldownSeconds";
    public static final String AUTOMATION_QUIET_START = "HihigramAutomationQuietStart";
    public static final String AUTOMATION_QUIET_END = "HihigramAutomationQuietEnd";
    public static final String AUTOMATION_LAST_RUN = "HihigramAutomationLastRun";
    public static final String AUTOMATION_TEMPLATES = "HihigramAutomationTemplates";

    // New idea 5/8: Reader 2.0
    public static final String READER2_MEDIA_BOOKMARKS = "HihigramReader2MediaBookmarks";
    public static final String READER2_SPOILER_COLLAPSE = "HihigramReader2SpoilerCollapse";
    public static final String READER2_BUBBLE_STYLE = "HihigramReader2BubbleStyle";
    public static final String READER2_FEED_PRUNER = "HihigramReader2FeedPruner";
    public static final String READER2_QUICK_TRANSLATE = "HihigramReader2QuickTranslate";
    public static final String READER2_CONTINUOUS = "HihigramReader2Continuous";
    public static final String READER2_TTS_AUTO_NEXT = "HihigramReader2TtsAutoNext";
    public static final String READER2_FEED_KEYWORDS = "HihigramReader2FeedKeywords";

    // New idea 6: Sync & Backup Hub
    public static final String SYNC_HUB_PROVIDER = "HihigramSyncHubProvider";
    public static final String SYNC_HUB_WEBDAV_URL = "HihigramSyncHubWebdavUrl";
    public static final String SYNC_HUB_WEBDAV_USER = "HihigramSyncHubWebdavUser";
    public static final String SYNC_HUB_WEBDAV_PASS = "HihigramSyncHubWebdavPass";
    public static final String SYNC_HUB_SELFHOST_URL = "HihigramSyncHubSelfhostUrl";
    public static final String SYNC_HUB_TOKEN = "HihigramSyncHubToken";
    public static final String SYNC_HUB_VERSIONING = "HihigramSyncHubVersioning";
    public static final String SYNC_HUB_VERSIONS = "HihigramSyncHubVersions";
    public static final String SYNC_HUB_READ_STATE = "HihigramSyncHubReadState";
    public static final String SYNC_HUB_QR_PAIRING = "HihigramSyncHubQrPairing";
    public static final String SYNC_HUB_AUTO_BACKUP = "HihigramSyncHubAutoBackup";
    public static final String SYNC_HUB_ENCRYPT = "HihigramSyncHubEncrypt";
    public static final String SYNC_HUB_LAST_AT = "HihigramSyncHubLastAt";

    // New idea 7: Link & Network Shield
    public static final String LINK_SHIELD_PROXY_GUARD = "HihigramLinkShieldProxyGuard";
    public static final String LINK_SHIELD_LOG_UI = "HihigramLinkShieldLogUi";
    public static final String LINK_SHIELD_ALLOWLIST = "HihigramLinkShieldAllowlist";
    public static final String LINK_SHIELD_STRICT = "HihigramLinkShieldStrict";
    public static final String LINK_SHIELD_LAST_RESOLVED = "HihigramLinkShieldLastResolved";
    public static final String LINK_SHIELD_VPN_GUARD = "HihigramLinkShieldVpnGuard";

    // New idea 9: Player 2.0
    public static final String PLAYER2_STYLE = "HihigramPlayer2Style";
    public static final String PLAYER2_DECODER = "HihigramPlayer2Decoder";
    public static final String PLAYER2_PARTICLES = "HihigramPlayer2Particles";
    public static final String PLAYER2_RHYTHM = "HihigramPlayer2Rhythm";
    public static final String PLAYER2_VOICE_TO_MUSIC = "HihigramPlayer2VoiceToMusic";
    public static final String PLAYER2_LYRICS_SIZE = "HihigramPlayer2LyricsSize";
    public static final String PLAYER2_SEEK_STEP = "HihigramPlayer2SeekStep";
    public static final String PLAYER2_CANVAS_STYLE = "HihigramPlayer2CanvasStyle";

    // New idea 10: Local-first layer
    public static final String LOCAL_FIRST_ENABLED = "HihigramLocalFirstEnabled";
    public static final String LOCAL_FIRST_WARN_SYNC = "HihigramLocalFirstWarnSync";
    public static final String LOCAL_FIRST_NOTE = "HihigramLocalFirstNote";

    // New idea 11: Camera 2.0
    public static final String CAMERA2_PRESET = "HihigramCamera2Preset";
    public static final String CAMERA2_ZOOM = "HihigramCamera2Zoom";
    public static final String CAMERA2_FALLBACK_SAFE = "HihigramCamera2FallbackSafe";
    public static final String CAMERA2_PRO_MODE = "HihigramCamera2ProMode";
    public static final String CAMERA2_HDR = "HihigramCamera2Hdr";

    // New idea 12: Menu & Action Bar Editor
    public static final String MENU2_REORDER = "HihigramMenu2Reorder";
    public static final String MENU2_PER_CHAT_TYPE = "HihigramMenu2PerChatType";
    public static final String MENU2_BLUR = "HihigramMenu2Blur";
    public static final String BUBBLE_BLUR = "HihigramBubbleBlur";
    public static final String MENU2_SEARCH = "HihigramMenu2Search";
    public static final String MENU2_ORDER_CHAT = "HihigramMenu2OrderChat";
    public static final String MENU2_ORDER_MESSAGE = "HihigramMenu2OrderMessage";
    public static final String MENU2_ORDER_CHAT_TYPE = "HihigramMenu2OrderChatType";

    // New idea 13: Speech & Subtitles offline
    public static final String SUB2_ENABLED = "HihigramSub2Enabled";
    public static final String SUB2_MODE = "HihigramSub2Mode";
    public static final String SUB2_LANGUAGE = "HihigramSub2Language";
    public static final String SUB2_AUTO_TRANSCRIBE = "HihigramSub2AutoTranscribe";
    public static final String SUB2_PROVIDER = "HihigramSub2Provider";
    public static final String SUB2_AUTO_TRANSLATE = "HihigramSub2AutoTranslate";
    public static final String SUB2_FONT_SIZE = "HihigramSub2FontSize";

    // New idea 14: Command Palette / Quick Actions
    public static final String CMDPAL_ENABLED = "HihigramCmdPalEnabled";
    public static final String CMDPAL_SHORTCUT = "HihigramCmdPalShortcut";
    public static final String CMDPAL_ACTIONS = "HihigramCmdPalActions";
    public static final String CMDPAL_RECENT = "HihigramCmdPalRecent";
    public static final String CMDPAL_TILE = "HihigramCmdPalTile";
    public static final String CMDPAL_ANONYMOUS = "HihigramCmdPalAnonymous";

    // New idea 15: Migration Hub
    public static final String MIGRATION_SOURCE = "HihigramMigrationSource";
    public static final String MIGRATION_VERSION_CHECK = "HihigramMigrationVersionCheck";
    public static final String MIGRATION_ROLLBACK = "HihigramMigrationRollback";
    public static final String MIGRATION_LAST_EXPORT = "HihigramMigrationLastExport";
    public static final String MIGRATION_AYU_DB_PATH = "HihigramMigrationAyuDbPath";
    public static final String MIGRATION_DRY_RUN = "HihigramMigrationDryRun";
    public static final String MIGRATION_AUTO_BACKUP = "HihigramMigrationAutoBackup";
    public static final String MIGRATION_LAST_RESULT = "HihigramMigrationLastResult";

    // Original profile names before a user is saved as a contact
    public static final String ORIGINAL_NAMES_ENABLED = "HihigramOriginalNamesEnabled";
    public static final String ORIGINAL_NAMES_MAP = "HihigramOriginalNamesMap";

    // Fork extras (composer / chat list / profile)
    public static final String PLAIN_TEXT_PASTE = "HihigramPlainTextPaste";
    public static final String MENTION_BY_ID = "HihigramMentionById";
    public static final String HIDE_NEW_CHAT_FAB = "HihigramHideNewChatFab";
    public static final String COPY_PROFILE_NAME = "HihigramCopyProfileName";
    public static final String DEFAULT_HIDE_FORWARD_SENDER = "HihigramDefaultHideForwardSender";

    // Shared internal/state keys
    public static final String VERSION_SEEN = "HihigramToolsVersionSeen";
    public static final String AI_KEY_ROTATION_INDEX = "HihigramAiKeyRotationIndex";
}
