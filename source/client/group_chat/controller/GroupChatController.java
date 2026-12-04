package group_chat.controller;

import account.view.UserListPanel;
import account.model.UserItem;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import file_notification.controller.FileClientManager;
import file_notification.notification.NotificationToast;
import group_chat.model.GroupItem;
import group_chat.model.MemberItem;
import group_chat.view.CreateGroupDialog;
import group_chat.view.GroupChatPanel;
import group_chat.view.GroupListPanel;
import group_chat.view.GroupMembersDialog;
import private_chat.model.ChatMessage;

import javax.swing.*;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class GroupChatController {
    private static final Gson gson = new Gson();
    private static final int HISTORY_PAGE_SIZE = 50;
    private static final int SEARCH_PAGE_SIZE = 50;
    private static final int JUMP_HISTORY_LIMIT = 100;
    private static final int MAX_JUMP_LOAD_PAGES = 10;

    private final JFrame parent;
    private final GroupListPanel listView;
    private final GroupChatPanel chatView;
    private final UserListPanel userListPanel;
    private final PrintWriter writer;
    private final String currentUsername;

    private GroupMembersDialog membersDialog;
    private int pendingOpenGroupId = 0;
    private int pendingJumpMessageId = 0;
    private int remainingJumpPages = 0;
    private Runnable showGroupTab; 

    public GroupChatController(JFrame parent, GroupListPanel listView, GroupChatPanel chatView,
            UserListPanel userListPanel, PrintWriter writer, String currentUsername) {
        this.parent = parent;
        this.listView = listView;
        this.chatView = chatView;
        this.userListPanel = userListPanel;
        this.writer = writer;
        this.currentUsername = currentUsername;

        initEventHandlers();
        loadGroups();
    }

    private void initEventHandlers() {
        listView.setGroupSelectListener(this::openGroup);

        listView.setCreateListener(this::showCreateDialog);

        chatView.setMembersListener(this::showMembersDialog);

        chatView.getMessageListPanel().setLoadOlderListener(this::loadOlderMessages);
        chatView.getSearchPanel().setSearchListener(this::searchGroupMessages);
        chatView.getSearchPanel().setResultSelectListener(msg -> jumpToMessage(msg.getId()));
        chatView.getSearchPanel().setCloseListener(this::cancelPendingJump);
        chatView.getMessageListPanel().setRecallListener(msg -> {
            JsonObject data = new JsonObject();
            data.addProperty("messageId", msg.getId());
            sendRequest("RECALL_GROUP_MESSAGE", data);
        });
        chatView.getMessageListPanel().setEditListener(msg -> chatView.getInputPanel().startEdit(msg));
        chatView.getMessageListPanel().setReplyListener(msg -> chatView.getInputPanel().startReply(msg));
        chatView.getMessageListPanel().setReplyClickListener(this::jumpToMessage);

        chatView.getInputPanel().setSendMessageListener(this::sendGroupMessage);
        chatView.getInputPanel().setEditMessageListener((msg, newContent) -> editGroupMessage(msg.getId(), newContent));

        chatView.getInputPanel().setSendFileListener((file, fileType) -> {
            int groupId = chatView.getCurrentGroupId();
            if (groupId != 0) {
                int replyToId = chatView.getInputPanel().getReplyingMessageId();
                if (FileClientManager.getInstance().sendGroupFile(writer, groupId, file, fileType, replyToId)) {
                    chatView.getInputPanel().cancelReply();
                }
            }
        });

        chatView.getInputPanel().setSendVoiceListener((wavBytes, durationSeconds) -> {
            int groupId = chatView.getCurrentGroupId();
            if (groupId != 0) {
                String fileName = "voice_" + System.currentTimeMillis() + ".wav";
                int replyToId = chatView.getInputPanel().getReplyingMessageId();
                if (FileClientManager.getInstance().sendGroupBytes(writer, groupId, wavBytes, fileName, "AUDIO", durationSeconds, replyToId)) {
                    chatView.getInputPanel().cancelReply();
                }
            }
        });
    }

    public void setShowGroupTab(Runnable showGroupTab) {
        this.showGroupTab = showGroupTab;
    }

    public static boolean isGroupAction(String action) {
        return "CREATE_GROUP_RESPONSE".equalsIgnoreCase(action)
                || "GET_MY_GROUPS_RESPONSE".equalsIgnoreCase(action)
                || "GET_GROUP_MEMBERS_RESPONSE".equalsIgnoreCase(action)
                || "ADD_GROUP_MEMBER_RESPONSE".equalsIgnoreCase(action)
                || "REMOVE_GROUP_MEMBER_RESPONSE".equalsIgnoreCase(action)
                || "TRANSFER_LEADER_RESPONSE".equalsIgnoreCase(action)
                || "LEAVE_GROUP_RESPONSE".equalsIgnoreCase(action)
                || "DELETE_GROUP_RESPONSE".equalsIgnoreCase(action)
                || "GROUP_DELETED".equalsIgnoreCase(action)
                || "SEND_GROUP_MESSAGE_RESPONSE".equalsIgnoreCase(action)
                || "SEND_GROUP_FILE_RESPONSE".equalsIgnoreCase(action)
                || "GET_GROUP_HISTORY_RESPONSE".equalsIgnoreCase(action)
                || "SEARCH_GROUP_MESSAGES_RESPONSE".equalsIgnoreCase(action)
                || "RECEIVE_GROUP_MESSAGE".equalsIgnoreCase(action)
                || "RECALL_GROUP_MESSAGE_RESPONSE".equalsIgnoreCase(action)
                || "GROUP_MESSAGE_RECALLED".equalsIgnoreCase(action)
                || "EDIT_GROUP_MESSAGE_RESPONSE".equalsIgnoreCase(action)
                || "GROUP_MESSAGE_EDITED".equalsIgnoreCase(action)
                || "GROUP_UPDATED".equalsIgnoreCase(action);
    }

    public void handleServerMessage(JsonObject msg) {
        String action = msg.get("action").getAsString();
        boolean success = msg.has("status") && "SUCCESS".equalsIgnoreCase(msg.get("status").getAsString());
        String message = msg.has("message") ? msg.get("message").getAsString() : "";
        JsonObject data = msg.has("data") && msg.get("data").isJsonObject() ? msg.getAsJsonObject("data") : null;

        SwingUtilities.invokeLater(() -> {
            switch (action) {
                case "GET_MY_GROUPS_RESPONSE":
                    if (success) onGroupsReceived(data);
                    break;
                case "GROUP_UPDATED":
                    loadGroups();
                    break;
                case "GROUP_DELETED":
                    onGroupDeleted(data);
                    break;
                case "GET_GROUP_MEMBERS_RESPONSE":
                    if (success) onMembersReceived(data);
                    break;
                case "GET_GROUP_HISTORY_RESPONSE":
                    if (success) onHistoryReceived(data);
                    break;
                case "SEARCH_GROUP_MESSAGES_RESPONSE":
                    if (success && data != null) onSearchResultsReceived(data);
                    else chatView.getSearchPanel().showError(message);
                    break;
                case "SEND_GROUP_MESSAGE_RESPONSE":
                case "SEND_GROUP_FILE_RESPONSE":
                    if (success) onMessageArrived(data, false);
                    else showError(message);
                    break;
                case "RECEIVE_GROUP_MESSAGE":
                    onMessageArrived(data, true);
                    showGroupNotification(data);
                    break;
                case "RECALL_GROUP_MESSAGE_RESPONSE":
                case "GROUP_MESSAGE_RECALLED":
                    if (success && data != null) {
                        if (data.has("fileId")) FileClientManager.getInstance().recallFile(data.get("fileId").getAsInt());
                        int messageId = data.get("messageId").getAsInt();
                        chatView.getInputPanel().cancelEditIfMatches(messageId);
                        chatView.getInputPanel().cancelReplyIfMatches(messageId);
                        if (chatView.getCurrentGroupId() == data.get("groupId").getAsInt()) {
                            chatView.getMessageListPanel().recallMessage(messageId);
                            chatView.getSearchPanel().removeMessage(messageId);
                        }
                    } else showError(message);
                    break;
                case "EDIT_GROUP_MESSAGE_RESPONSE":
                case "GROUP_MESSAGE_EDITED":
                    if (success && data != null) {
                        if (chatView.getCurrentGroupId() == data.get("groupId").getAsInt()) {
                            int messageId = data.get("messageId").getAsInt();
                            String content = data.get("content").getAsString();
                            chatView.getInputPanel().updateReplyPreviewIfMatches(messageId, content);
                            chatView.getMessageListPanel().editMessage(messageId, content);
                            chatView.getSearchPanel().updateMessage(messageId, content);
                        }
                    } else showError(message);
                    break;
                case "CREATE_GROUP_RESPONSE":
                    if (success) pendingOpenGroupId = data.get("groupId").getAsInt();
                    else showError(message);
                    break;
                default:
                    if (!success) showError(message);
                    break;
            }
        });
    }

    private void sendRequest(String action, JsonObject data) {
        JsonObject req = new JsonObject();
        req.addProperty("action", action);
        req.add("data", data);
        writer.println(gson.toJson(req));
    }

    public void loadGroups() {
        sendRequest("GET_MY_GROUPS", new JsonObject());
    }

    private void openGroup(GroupItem group) {
        cancelPendingJump();
        if (membersDialog != null) {
            membersDialog.setVisible(false);
        }
        chatView.getInputPanel().cancelEdit();
        chatView.getInputPanel().cancelReply();
        chatView.showGroup(group);
        chatView.getMessageListPanel().clearMessages();
        requestHistory(group.getId(), 0);
    }

    // Tải thêm một trang tin cũ hơn tin cũ nhất đang hiển thị
    private void loadOlderMessages() {
        int groupId = chatView.getCurrentGroupId();
        int oldestId = chatView.getMessageListPanel().getOldestMessageId();
        if (groupId != 0 && oldestId > 0) {
            requestHistory(groupId, oldestId, HISTORY_PAGE_SIZE);
        }
    }

    // Gửi GET_GROUP_HISTORY, beforeId = 0 là lấy trang mới nhất
    private void requestHistory(int groupId, int beforeId) {
        requestHistory(groupId, beforeId, HISTORY_PAGE_SIZE);
    }

    private void requestHistory(int groupId, int beforeId, int limit) {
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        data.addProperty("limit", limit);
        if (beforeId > 0) {
            data.addProperty("beforeId", beforeId);
        }
        sendRequest("GET_GROUP_HISTORY", data);
    }

    // Gửi SEARCH_GROUP_MESSAGES cho nhóm đang mở
    private void searchGroupMessages(String keyword, int beforeId) {
        int groupId = chatView.getCurrentGroupId();
        if (groupId == 0 || keyword == null || keyword.trim().isEmpty()) {
            return;
        }
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        data.addProperty("keyword", keyword.trim());
        data.addProperty("limit", SEARCH_PAGE_SIZE);
        if (beforeId > 0) {
            data.addProperty("beforeId", beforeId);
        }
        sendRequest("SEARCH_GROUP_MESSAGES", data);
    }

    private void jumpToMessage(int messageId) {
        if (messageId <= 0) return;
        if (chatView.getMessageListPanel().scrollToMessage(messageId)) {
            cancelPendingJump();
            return;
        }
        int groupId = chatView.getCurrentGroupId();
        int oldestId = chatView.getMessageListPanel().getOldestMessageId();
        if (groupId != 0 && chatView.getMessageListPanel().hasMoreMessages() && oldestId > messageId) {
            pendingJumpMessageId = messageId;
            remainingJumpPages = MAX_JUMP_LOAD_PAGES;
            requestHistory(groupId, oldestId, JUMP_HISTORY_LIMIT);
        }
    }

    private void cancelPendingJump() {
        pendingJumpMessageId = 0;
        remainingJumpPages = 0;
    }

    private void sendGroupMessage(String content) {
        int groupId = chatView.getCurrentGroupId();
        if (groupId == 0 || content.trim().isEmpty()) {
            return;
        }

        if (content.trim().length() > 2000) {
            showError("Tin nhắn tối đa 2000 ký tự!");
            return;
        }
        int replyToId = chatView.getInputPanel().getReplyingMessageId();
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        data.addProperty("content", content);
        if (replyToId > 0) {
            data.addProperty("replyToMessageId", replyToId);
        }
        sendRequest("SEND_GROUP_MESSAGE", data);
        chatView.getInputPanel().cancelReply();
    }

    private void editGroupMessage(int messageId, String content) {
        if (messageId <= 0 || content.trim().isEmpty()) {
            return;
        }
        if (content.trim().length() > 2000) {
            showError("Tin nhắn tối đa 2000 ký tự!");
            return;
        }
        JsonObject data = new JsonObject();
        data.addProperty("messageId", messageId);
        data.addProperty("content", content);
        sendRequest("EDIT_GROUP_MESSAGE", data);
        chatView.getInputPanel().cancelEdit();
    }

    private void requestMembers(int groupId) {
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        sendRequest("GET_GROUP_MEMBERS", data);
    }

    // Mở hộp thoại tạo nhóm
    private void showCreateDialog() {
        CreateGroupDialog dialog = new CreateGroupDialog(parent, userListPanel.getUsers(), (name, members) -> {
            JsonObject data = new JsonObject();
            data.addProperty("name", name);
            JsonArray arr = new JsonArray();
            for (String m : members) {
                arr.add(m);
            }
            data.add("members", arr);
            sendRequest("CREATE_GROUP", data);
        });
        dialog.setVisible(true);
    }

    // Mở hộp thoại danh sách thành viên của nhóm đang chat
    private void showMembersDialog() {
        if (chatView.getCurrentGroup() == null) {
            return;
        }
        if (membersDialog == null) {
            membersDialog = new GroupMembersDialog(parent, currentUsername, new GroupMembersDialog.Actions() {
                @Override
                public void onAddMember() {
                    addMember();
                }

                @Override
                public void onRemoveMember(String username) {
                    removeMember(username);
                }

                @Override
                public void onTransferLeader(String username) {
                    transferLeader(username);
                }

                @Override
                public void onLeaveGroup() {
                    leaveGroup();
                }

                @Override
                public void onDeleteGroup() {
                    deleteGroup();
                }
            });
        }
        requestMembers(chatView.getCurrentGroupId());
        membersDialog.setVisible(true);
    }

    // Thêm thành viên nhóm
    private void addMember() {
        List<UserItem> candidates = new ArrayList<>();
        for (UserItem user : userListPanel.getUsers()) {
            if (!isInGroup(user.getUsername())) {
                candidates.add(user);
            }
        }
        if (candidates.isEmpty()) {
            JOptionPane.showMessageDialog(membersDialog, "Không còn người dùng nào để thêm!");
            return;
        }

        String[] labels = new String[candidates.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = candidates.get(i).getFullName() + " (@" + candidates.get(i).getUsername() + ")";
        }
        Object chosen = JOptionPane.showInputDialog(membersDialog, "Chọn người cần thêm:", "Thêm thành viên",
                JOptionPane.QUESTION_MESSAGE, null, labels, labels[0]);
        if (chosen == null) {
            return;
        }

        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(chosen)) {
                sendMemberRequest("ADD_GROUP_MEMBER", candidates.get(i).getUsername());
            }
        }
    }

    // Xóa thành viên
    private void removeMember(String username) {
        int ok = JOptionPane.showConfirmDialog(membersDialog, "Xóa @" + username + " khỏi nhóm?", "Xác nhận",
                JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            sendMemberRequest("REMOVE_GROUP_MEMBER", username);
        }
    }

    // Chuyển quyền trưởng nhóm
    private void transferLeader(String username) {
        int ok = JOptionPane.showConfirmDialog(membersDialog,
                "Chuyển quyền trưởng nhóm cho @" + username + "?", "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            sendMemberRequest("TRANSFER_LEADER", username);
        }
    }

    // Rời khỏi nhóm đang mở
    private void leaveGroup() {
        int ok = JOptionPane.showConfirmDialog(membersDialog, "Bạn chắc chắn muốn rời nhóm?", "Xác nhận",
                JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            JsonObject data = new JsonObject();
            data.addProperty("groupId", chatView.getCurrentGroupId());
            sendRequest("LEAVE_GROUP", data);
        }
    }

    // Xóa nhóm
    private void deleteGroup() {
        GroupItem group = chatView.getCurrentGroup();
        if (group == null) {
            return;
        }
        int ok = JOptionPane.showConfirmDialog(membersDialog,
                "Xóa nhóm \"" + group.getName() + "\"?\nToàn bộ thành viên và tin nhắn của nhóm sẽ bị xóa, không thể hoàn tác.",
                "Xác nhận xóa nhóm", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok == JOptionPane.YES_OPTION) {
            JsonObject data = new JsonObject();
            data.addProperty("groupId", group.getId());
            sendRequest("DELETE_GROUP", data);
        }
    }

    // Gửi yêu cầu có kèm groupId và username (thêm / xóa / chuyển quyền)
    private void sendMemberRequest(String action, String username) {
        JsonObject data = new JsonObject();
        data.addProperty("groupId", chatView.getCurrentGroupId());
        data.addProperty("username", username);
        sendRequest(action, data);
    }

    // Kiểm tra một user đã nằm trong nhóm
    private boolean isInGroup(String username) {
        for (MemberItem m : membersDialog.getMembers()) {
            if (m.getUsername().equalsIgnoreCase(username)) {
                return true;
            }
        }
        return false;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(parent, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
    }

    private void onGroupsReceived(JsonObject data) {
        List<GroupItem> groups = new ArrayList<>();
        for (JsonElement elem : data.getAsJsonArray("groups")) {
            groups.add(GroupItem.fromJson(elem.getAsJsonObject()));
        }

        GroupItem created = findGroup(groups, pendingOpenGroupId);
        if (created != null) {
            pendingOpenGroupId = 0;
            listView.setGroups(groups, created.getId());
            openGroup(created);
            return;
        }

        GroupItem current = chatView.getCurrentGroup();
        int currentId = chatView.getCurrentGroupId();
        GroupItem updated = findGroup(groups, currentId);
        listView.setGroups(groups, currentId);

        if (current != null && updated == null) {
            chatView.showPlaceholder();
            if (membersDialog != null) {
                membersDialog.setVisible(false);
            }
            JOptionPane.showMessageDialog(parent, "Bạn không còn ở trong nhóm \"" + current.getName() + "\"");
        } else if (updated != null) {
            chatView.updateGroup(updated);
            if (membersDialog != null && membersDialog.isVisible()) {
                requestMembers(updated.getId());
            }
        }
    }

    private void onGroupDeleted(JsonObject data) {
        int groupId = data.get("groupId").getAsInt();
        String groupName = data.get("groupName").getAsString();
        String deletedBy = data.get("deletedBy").getAsString();

        if (groupId == chatView.getCurrentGroupId()) {
            chatView.showPlaceholder();
            if (membersDialog != null) {
                membersDialog.setVisible(false);
            }
        }
        String text = deletedBy.equalsIgnoreCase(currentUsername)
                ? "Đã xóa nhóm \"" + groupName + "\"."
                : "Nhóm \"" + groupName + "\" đã bị trưởng nhóm @" + deletedBy + " xóa.";
        JOptionPane.showMessageDialog(parent, text);
        loadGroups();
    }

    // Nhận danh sách thành viên
    private void onMembersReceived(JsonObject data) {
        if (membersDialog == null || data.get("groupId").getAsInt() != chatView.getCurrentGroupId()) {
            return;
        }
        List<MemberItem> members = new ArrayList<>();
        for (JsonElement elem : data.getAsJsonArray("members")) {
            members.add(MemberItem.fromJson(elem.getAsJsonObject()));
        }
        membersDialog.setMembers(chatView.getCurrentGroup().getName(), members);
    }

    // Nhận lịch sử tin nhắn của nhóm đang mở
    private void onHistoryReceived(JsonObject data) {
        int groupId = data.get("groupId").getAsInt();
        if (groupId != chatView.getCurrentGroupId()) {
            return;
        }
        List<ChatMessage> list = new ArrayList<>();
        for (JsonElement elem : data.getAsJsonArray("messages")) {
            list.add(ChatMessage.fromJson(elem.getAsJsonObject(), currentUsername));
        }

        int beforeId = data.has("beforeId") ? data.get("beforeId").getAsInt() : 0;
        boolean hasMore = data.has("hasMore") && data.get("hasMore").getAsBoolean();
        if (beforeId > 0) {
            chatView.getMessageListPanel().prependMessages(list, hasMore);
        } else {
            chatView.getMessageListPanel().setMessages(list, hasMore);
        }
        if (pendingJumpMessageId > 0) {
            if (chatView.getMessageListPanel().scrollToMessage(pendingJumpMessageId)) {
                cancelPendingJump();
            } else {
                int oldestId = chatView.getMessageListPanel().getOldestMessageId();
                if (hasMore && remainingJumpPages > 0 && oldestId > pendingJumpMessageId) {
                    remainingJumpPages--;
                    requestHistory(groupId, oldestId, JUMP_HISTORY_LIMIT);
                } else {
                    cancelPendingJump();
                }
            }
        }
    }

    private void onSearchResultsReceived(JsonObject data) {
        if (data.get("groupId").getAsInt() != chatView.getCurrentGroupId()) {
            return;
        }
        String keyword = data.has("keyword") ? data.get("keyword").getAsString() : "";
        int beforeId = data.has("beforeId") ? data.get("beforeId").getAsInt() : 0;
        boolean hasMore = data.has("hasMore") && data.get("hasMore").getAsBoolean();
        List<ChatMessage> list = new ArrayList<>();
        if (data.has("messages") && data.get("messages").isJsonArray()) {
            for (JsonElement elem : data.getAsJsonArray("messages")) {
                list.add(ChatMessage.fromJson(elem.getAsJsonObject(), currentUsername));
            }
        }
        chatView.getSearchPanel().setResults(keyword, list, beforeId, hasMore);
    }

    // Nhận tin nhắn mới
    private void onMessageArrived(JsonObject data, boolean fromOthers) {
        int groupId = data.get("groupId").getAsInt();
        if (groupId == chatView.getCurrentGroupId()) {
            chatView.getMessageListPanel().addMessage(ChatMessage.fromJson(data, currentUsername));
        } else if (fromOthers) {
            listView.addUnread(groupId);
        }
    }

    // Hiện thông báo nổi cho tin nhóm
    private void showGroupNotification(JsonObject data) {
        int groupId = data.get("groupId").getAsInt();
        boolean watching = groupId == chatView.getCurrentGroupId() && chatView.isShowing() && parent.isActive();
        if (watching) {
            return;
        }

        String groupName = listView.getGroupName(groupId);
        String title = groupName != null ? groupName : "Nhóm #" + groupId;
        String sender = data.has("senderFullName") && !data.get("senderFullName").isJsonNull()
                ? data.get("senderFullName").getAsString()
                : data.get("sender").getAsString();

        String type = "TEXT";
        String text;
        if (data.has("fileType") && !data.get("fileType").isJsonNull()) {
            type = data.get("fileType").getAsString().toUpperCase();
            String fileName = data.has("fileName") ? data.get("fileName").getAsString() : "";
            switch (type) {
                case "IMAGE":
                    text = "đã gửi một hình ảnh";
                    break;
                case "AUDIO":
                    text = "đã gửi một đoạn ghi âm";
                    break;
                case "VIDEO":
                    text = "đã gửi một video";
                    break;
                default:
                    text = "đã gửi tệp " + fileName;
                    break;
            }
            text = sender + " " + text;
        } else {
            String content = data.has("content") ? data.get("content").getAsString() : "";
            text = sender + ": " + content;
        }

        NotificationToast.showNotification(parent, type, title, text, () -> {
            if (showGroupTab != null) {
                showGroupTab.run();
            }
            listView.selectGroup(groupId);
            parent.toFront();
        });
    }

    // Tìm nhóm theo id trong danh sách
    private GroupItem findGroup(List<GroupItem> groups, int groupId) {
        for (GroupItem g : groups) {
            if (g.getId() == groupId) {
                return g;
            }
        }
        return null;
    }
}
