package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.DialogsActivity;

import java.util.ArrayList;

import tw.nekomimi.nekogram.helpers.HihigramPinnedChannels;
import xyz.nextalone.nagram.NaConfig;

/** Manage local search shortcuts without altering Telegram's pinned dialogs or membership. */
public class HihigramPinnedChannelsActivity extends BaseNekoSettingsActivity {
    private final ArrayList<Long> channelIds = new ArrayList<>();
    private final long ownerId;
    private DialogsActivity picker;
    private int enabledRow;
    private int infoRow;
    private int addRow;
    private int channelsStartRow;
    private int channelsEndRow;
    private int emptyRow;
    private int footerRow;

    public HihigramPinnedChannelsActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramPinnedChannelsActivity(int account) {
        super();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        setCurrentAccount(account);
        ownerId = getUserConfig().getClientUserId();
    }

    private boolean isOwnerActive() {
        return !isFinished && ownerId != 0 && getUserConfig().isClientActivated()
                && getUserConfig().getClientUserId() == ownerId;
    }

    @Override
    public boolean onFragmentCreate() {
        return isOwnerActive() && super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        if (picker != null) {
            picker.setDelegate(null);
            picker = null;
        }
        super.onFragmentDestroy();
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.HihigramPinnedChannelsTitle);
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    @Override
    public void onResume() {
        updateRows();
        super.onResume();
        if (!isOwnerActive()) {
            finishFragment();
            return;
        }
        HihigramPinnedChannels.loadChannels(currentAccount, () -> {
            if (isOwnerActive() && listAdapter != null) {
                listAdapter.notifyDataSetChanged();
            }
        });
    }

    @Override
    protected void updateRows() {
        super.updateRows();
        channelIds.clear();
        if (isOwnerActive()) {
            channelIds.addAll(HihigramPinnedChannels.getIds(currentAccount));
        }
        enabledRow = rowCount++;
        infoRow = rowCount++;
        addRow = rowCount++;
        channelsStartRow = rowCount;
        rowCount += channelIds.size();
        channelsEndRow = rowCount;
        emptyRow = channelIds.isEmpty() ? rowCount++ : -1;
        footerRow = rowCount++;
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (!isOwnerActive() || getParentActivity() == null) {
            return;
        }
        if (position == enabledRow) {
            boolean enabled = NaConfig.INSTANCE.getPinnedSearchChannels().toggleConfigBool();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(enabled);
            }
        } else if (position == addRow) {
            if (channelIds.size() >= HihigramPinnedChannels.MAX_CHANNELS) {
                showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle(getActionBarTitle())
                        .setMessage(LocaleController.formatString(R.string.HihigramPinnedChannelsLimit, HihigramPinnedChannels.MAX_CHANNELS))
                        .setPositiveButton(getString(R.string.OK), null).create());
                return;
            }
            Bundle args = new Bundle();
            args.putBoolean("onlySelect", true);
            args.putBoolean("checkCanWrite", false);
            args.putBoolean("allowSwitchAccount", false);
            args.putBoolean("allowGlobalSearch", false);
            args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_CHANNELS_ONLY);
            picker = new DialogsActivity(args);
            picker.setCurrentAccount(currentAccount);
            picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
                if (!isOwnerActive() || fragment.getCurrentAccount() != currentAccount) {
                    fragment.finishFragment();
                    return false;
                }
                // This is a single-channel picker. Validate the complete selection before writing anything.
                TLRPC.Chat chat = dids != null && dids.size() == 1 && dids.get(0).topicId == 0
                        && dids.get(0).dialogId < 0 ? getMessagesController().getChat(-dids.get(0).dialogId) : null;
                if (!HihigramPinnedChannels.isChannel(chat)) {
                    fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                            .setTitle(getActionBarTitle())
                            .setMessage(getString(R.string.HihigramPinnedChannelsChannelOnly))
                            .setPositiveButton(getString(R.string.OK), null).create());
                    return false;
                }
                if (!HihigramPinnedChannels.add(currentAccount, chat)) {
                    fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                            .setTitle(getActionBarTitle())
                            .setMessage(LocaleController.formatString(R.string.HihigramPinnedChannelsLimit, HihigramPinnedChannels.MAX_CHANNELS))
                            .setPositiveButton(getString(R.string.OK), null).create());
                    return false;
                }
                updateRows();
                if (listAdapter != null) {
                    listAdapter.notifyDataSetChanged();
                }
                fragment.finishFragment();
                picker = null;
                return true;
            });
            if (!presentFragment(picker)) {
                picker.setDelegate(null);
                picker = null;
            }
        } else if (position >= channelsStartRow && position < channelsEndRow) {
            long id = channelIds.get(position - channelsStartRow);
            TLRPC.Chat chat = getMessagesController().getChat(id);
            String title = chat != null ? chat.title : LocaleController.formatString(R.string.HihigramPinnedChannelId, id);
            showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                    .setTitle(title)
                    .setMessage(getString(R.string.HihigramPinnedChannelsRemoveMessage))
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .setPositiveButton(getString(R.string.HihigramPinnedChannelsRemove), (dialog, which) -> {
                        if (isOwnerActive()) {
                            HihigramPinnedChannels.remove(currentAccount, id);
                            updateRows();
                            if (listAdapter != null) {
                                listAdapter.notifyDataSetChanged();
                            }
                        }
                    }).create());
        }
    }

    private class ListAdapter extends BaseListAdapter {
        ListAdapter(Context context) {
            super(context);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == enabledRow) {
                return TYPE_CHECK;
            } else if (position == addRow) {
                return TYPE_SETTINGS;
            } else if (position >= channelsStartRow && position < channelsEndRow) {
                return TYPE_DETAIL_SETTINGS;
            }
            return TYPE_INFO_PRIVACY;
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, boolean partial) {
            if (position == enabledRow) {
                ((TextCheckCell) holder.itemView).setTextAndCheck(getString(R.string.HihigramPinnedChannelsEnabled),
                        NaConfig.INSTANCE.getPinnedSearchChannels().Bool(), false);
            } else if (position == infoRow) {
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(R.string.HihigramPinnedChannelsInfo));
            } else if (position == addRow) {
                ((TextSettingsCell) holder.itemView).setText(getString(R.string.HihigramPinnedChannelsAdd), !channelIds.isEmpty());
            } else if (position >= channelsStartRow && position < channelsEndRow) {
                long id = channelIds.get(position - channelsStartRow);
                TLRPC.Chat chat = getMessagesController().getChat(id);
                TextDetailSettingsCell cell = (TextDetailSettingsCell) holder.itemView;
                cell.setMultilineDetail(true);
                cell.setTextAndValue(chat != null ? chat.title : LocaleController.formatString(R.string.HihigramPinnedChannelId, id),
                        getString(R.string.HihigramPinnedChannelsTapToRemove), position < channelsEndRow - 1);
            } else if (position == emptyRow) {
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(R.string.HihigramPinnedChannelsEmpty));
            } else if (position == footerRow) {
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(R.string.HihigramPinnedChannelsFooter));
            }
        }
    }
}
