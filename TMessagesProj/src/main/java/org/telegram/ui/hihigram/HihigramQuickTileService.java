package org.telegram.ui.hihigram;

import static android.service.quicksettings.Tile.STATE_ACTIVE;
import static android.service.quicksettings.Tile.STATE_INACTIVE;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.hihigram.HihigramGlyph;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-8 Quick Settings tile: shows the current state and toggles the configured
 * proxy / ghost / anonymous shortcuts.
 */
public class HihigramQuickTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!HihigramGlyph.qsTileEnabled()) {
            updateTile();
            return;
        }
        int clicks = HihigramPrefs.getLong("HihigramQsTileClicks", 0) > Integer.MAX_VALUE
                ? 0 : (int) HihigramPrefs.getLong("HihigramQsTileClicks", 0);
        HihigramPrefs.setLong("HihigramQsTileClicks", clicks + 1);
        boolean proxy = HihigramGlyph.tileProxy();
        boolean ghost = HihigramGlyph.tileGhost();
        boolean anonymous = HihigramGlyph.tileAnonymous();
        int modeCount = (proxy ? 1 : 0) + (ghost ? 1 : 0) + (anonymous ? 1 : 0);
        if (modeCount == 0) {
            // No explicit mode: cycle all three toggles together as a single switch.
            toggleProxy();
            updateTile();
            return;
        }
        // Pick the enabled mode matching the click counter; toggle it.
        int slot = clicks % modeCount;
        if (proxy) {
            if (slot == 0) {
                toggleProxy();
                updateTile();
                return;
            }
            slot--;
        }
        if (ghost) {
            if (slot == 0) {
                NekoConfig.toggleGhostMode();
                updateTile();
                return;
            }
            slot--;
        }
        if (anonymous) {
            HihigramPrefs.toggleBool(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS, false);
            updateTile();
        }
    }

    private boolean proxyEnabled() {
        return MessagesController.getGlobalMainSettings().getBoolean("proxy_enabled", false);
    }

    private void toggleProxy() {
        SharedConfig.setProxyEnable(!proxyEnabled());
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean active = proxyEnabled()
                || NekoConfig.isGhostModeActive()
                || HihigramPrefs.getBool(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS, false);
        tile.setState(active ? STATE_ACTIVE : STATE_INACTIVE);
        try {
            tile.setIcon(Icon.createWithResource(this, R.drawable.msg_secret));
        } catch (Throwable ignored) {
        }
        tile.setLabel(getString(R.string.HihigramP2QsTileLabel));
        tile.updateTile();
    }
}
