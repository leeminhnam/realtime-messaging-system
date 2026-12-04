package private_chat.controller;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import file_notification.controller.FileClientManager;
import private_chat.model.ChatMessage;
import private_chat.model.ChatPartner;
import private_chat.view.PrivateChatPanel;

import javax.swing.*;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

public class PrivateChatController {
    private static final Gson gson = new Gson();
    private static final int HISTORY_PAGE_SIZE = 50;
    private static final int SEARCH_PAGE_SIZE = 50;
    private static final int JUMP_HISTORY_LIMIT = 100;
    private static final int MAX_JUMP_LOAD_PAGES = 10;

    private final PrivateChatPanel view;
    private final PrintWriter writer;
    private final String currentUsername;
    private Consumer<String> unreadListener = username -> {};
    private Consumer<String> chatReadListener = username -> {};
    private boolean chatVisible = true;
    private BooleanSupplier windowActive = () -> true;
    private int pendingJumpMessageId = 0;
    private int remainingJumpPages = 0;

    public void setWindowActiveSupplier(BooleanSupplier supplier) {
        windowActive = supplier;
    }

    private boolean isWatchingChat() {
        return chatVisible && windowActive.getAsBoolean();
    }

    // Khi quay lại cửa sổ, chỉ đọc nếu đang ở tab chat riêng
    public void onWindowActivated() {
        if (!isWatchingChat()) return;
        String partner = view.getCurrentPartnerUsername();
        if (partner != null) {
            chatReadListener.accept(partner);
            markMessagesRead(activeConversationId);
        }
    }
    private int activeConversationId;

    public void setUnreadListener(Consumer<String> listener) {
        unreadListener = listener;
    }

    public void setChatReadListener(Consumer<String> listener) {
        chatReadListener = listener;
    }

    // MainFrame gọi khi đổi tab; trở lại chat riêng thì đọc hội thoại đang hiện
    public void setChatVisible(boolean visible) {
        chatVisible = visible;
        onWindowActivated();
    }

    private void markMessagesRead(int conversationId) {
        if (conversationId <= 0) return;
        JsonObject req = new JsonObject();
        req.addProperty("action", "MARK_MESSAGES_READ");
        JsonObject data = new JsonObject();
        data.addProperty("conversationId", conversationId);
        req.add("data", data);
        writer.println(gson.toJson(req));
    }

    public PrivateChatController(PrivateChatPanel view, PrintWriter writer, String currentUsername) {
        this.view = view;
        this.writer = writer;
        this.currentUsername = currentUsername;

        FileClientManager.getInstance().setWriter(writer);

        initEventHandlers();
    }

    private void initEventHandlers() {
        view.getMessageListPanel().setRecallListener(msg -> {
            JsonObject req = new JsonObject();
            req.addProperty("action", "RECALL_PRIVATE_MESSAGE");
            JsonObject data = new JsonObject();
            data.addProperty("messageId", msg.getId());
            req.add("data", data);
            writer.println(gson.toJson(req));
        });

        view.getMessageListPanel().setEditListener(msg -> view.getInputPanel().startEdit(msg));
        view.getMessageListPanel().setReplyListener(msg -> {
            ChatPartner partner = view.getHeaderPanel().getCurrentPartner();
            String partnerName = (!msg.isMine() && partner != null) ? partner.getFullName() : null;
            view.getInputPanel().startReply(msg, partnerName);
        });
        view.getMessageListPanel().setReplyClickListener(this::jumpToMessage);

        // Bấm "Xem tin nhắn cũ hơn"
        view.getMessageListPanel().setLoadOlderListener(this::loadOlderMessages);

        // Tìm kiếm tin nhắn trong hội thoại đang mở
        view.getSearchPanel().setSearchListener(this::searchPrivateMessages);
        view.getSearchPanel().setResultSelectListener(msg -> jumpToMessage(msg.getId()));
        view.getSearchPanel().setCloseListener(this::cancelPendingJump);

        // Gửi tin chữ
        view.getInputPanel().setSendMessageListener(content -> {
            sendPrivateMessage(content);
        });

        view.getInputPanel().setEditMessageListener((msg, newContent) -> {
            editPrivateMessage(msg.getId(), newContent);
        });

        // Gửi tệp (ảnh, video, tài liệu)
        view.getInputPanel().setSendFileListener((file, fileType) -> {
            String receiver = view.getCurrentPartnerUsername();
            if (receiver != null && !receiver.trim().isEmpty()) {
                int replyToId = view.getInputPanel().getReplyingMessageId();
                if (FileClientManager.getInstance().sendFile(writer, receiver, file, fileType, 0, "", replyToId)) {
                    view.getInputPanel().cancelReply();
                }
            }
        });

        // Gửi ghi âm
        view.getInputPanel().setSendVoiceListener((wavBytes, durationSeconds) -> {
            String receiver = view.getCurrentPartnerUsername();
            if (receiver != null && !receiver.trim().isEmpty()) {
                String fileName = "voice_" + System.currentTimeMillis() + ".wav";
                int replyToId = view.getInputPanel().getReplyingMessageId();
                if (FileClientManager.getInstance().sendBytes(writer, receiver, wavBytes, fileName, "AUDIO", durationSeconds, "", replyToId)) {
                    view.getInputPanel().cancelReply();
                }
            }
        });
    }

    // Mở hội thoại với người được chọn trong danh bạ
    public void openChatWith(ChatPartner partner) {
        activeConversationId = 0;
        cancelPendingJump();
        if (partner == null) {
            view.showPlaceholder();
            return;
        }

        // Chuyển sang khung chat
        view.getInputPanel().cancelEdit();
        view.getInputPanel().cancelReply();
        view.showChat(partner);
        view.getMessageListPanel().clearMessages();
        chatReadListener.accept(partner.getUsername());

        // Tải lịch sử
        requestHistory(partner.getUsername(), 0);
    }

    // Tải thêm một trang tin cũ hơn tin cũ nhất đang hiển thị
    private void loadOlderMessages() {
        String partner = view.getCurrentPartnerUsername();
        int oldestId = view.getMessageListPanel().getOldestMessageId();
        if (partner != null && oldestId > 0) {
            requestHistory(partner, oldestId, HISTORY_PAGE_SIZE);
        }
    }

    // Gửi GET_CHAT_HISTORY, beforeId = 0 là lấy trang mới nhất
    private void requestHistory(String targetUser, int beforeId) {
        requestHistory(targetUser, beforeId, HISTORY_PAGE_SIZE);
    }

    private void requestHistory(String targetUser, int beforeId, int limit) {
        JsonObject req = new JsonObject();
        req.addProperty("action", "GET_CHAT_HISTORY");
        JsonObject data = new JsonObject();
        data.addProperty("targetUser", targetUser);
        data.addProperty("limit", limit);
        if (beforeId > 0) {
            data.addProperty("beforeId", beforeId);
        }
        req.add("data", data);

        writer.println(gson.toJson(req));
    }

    // Gửi SEARCH_PRIVATE_MESSAGES cho hội thoại đang mở
    private void searchPrivateMessages(String keyword, int beforeId) {
        String partner = view.getCurrentPartnerUsername();
        if (partner == null || keyword == null || keyword.trim().isEmpty()) {
            return;
        }
        JsonObject req = new JsonObject();
        req.addProperty("action", "SEARCH_PRIVATE_MESSAGES");
        JsonObject data = new JsonObject();
        data.addProperty("targetUser", partner);
        data.addProperty("keyword", keyword.trim());
        data.addProperty("limit", SEARCH_PAGE_SIZE);
        if (beforeId > 0) {
            data.addProperty("beforeId", beforeId);
        }
        req.add("data", data);

        writer.println(gson.toJson(req));
    }

    private void jumpToMessage(int messageId) {
        if (messageId <= 0) return;
        if (view.getMessageListPanel().scrollToMessage(messageId)) {
            cancelPendingJump();
            return;
        }
        String partner = view.getCurrentPartnerUsername();
        int oldestId = view.getMessageListPanel().getOldestMessageId();
        if (partner != null && view.getMessageListPanel().hasMoreMessages() && oldestId > messageId) {
            pendingJumpMessageId = messageId;
            remainingJumpPages = MAX_JUMP_LOAD_PAGES;
            requestHistory(partner, oldestId, JUMP_HISTORY_LIMIT);
        }
    }

    private void cancelPendingJump() {
        pendingJumpMessageId = 0;
        remainingJumpPages = 0;
    }

    // Gửi tin nhắn lên Server
    public void sendPrivateMessage(String content) {
        String receiver = view.getCurrentPartnerUsername();
        if (receiver == null || receiver.trim().isEmpty() || content.trim().isEmpty()) {
            return;
        }

        int replyToId = view.getInputPanel().getReplyingMessageId();

        JsonObject req = new JsonObject();
        req.addProperty("action", "SEND_PRIVATE_MESSAGE");
        JsonObject data = new JsonObject();
        data.addProperty("receiver", receiver);
        data.addProperty("content", content);
        if (replyToId > 0) {
            data.addProperty("replyToMessageId", replyToId);
        }
        req.add("data", data);

        writer.println(gson.toJson(req));
        view.getInputPanel().cancelReply();
    }

    public void editPrivateMessage(int messageId, String content) {
        if (messageId <= 0 || content.trim().isEmpty()) {
            return;
        }
        JsonObject req = new JsonObject();
        req.addProperty("action", "EDIT_PRIVATE_MESSAGE");
        JsonObject data = new JsonObject();
        data.addProperty("messageId", messageId);
        data.addProperty("content", content);
        req.add("data", data);
        writer.println(gson.toJson(req));
        view.getInputPanel().cancelEdit();
    }

    // GET_CHAT_HISTORY_RESPONSE
    public void onChatHistoryReceived(JsonObject resData) {
        if (resData == null) return;

        String targetUser = resData.has("targetUser") ? resData.get("targetUser").getAsString() : "";
        int beforeId = resData.has("beforeId") ? resData.get("beforeId").getAsInt() : 0;
        boolean hasMore = resData.has("hasMore") && resData.get("hasMore").getAsBoolean();
        List<ChatMessage> list = new ArrayList<>();
        if (resData.has("messages")) {
            JsonArray arr = resData.getAsJsonArray("messages");
            for (JsonElement elem : arr) {
                ChatMessage msg = ChatMessage.fromJson(elem.getAsJsonObject(), currentUsername);
                if (msg != null) {
                    list.add(msg);
                }
            }
        }
        SwingUtilities.invokeLater(() -> {
            // Kiểm tra trên EDT vì người dùng có thể đã đổi hội thoại trong lúc chờ
            String activeUser = view.getCurrentPartnerUsername();
            if (activeUser != null && activeUser.equalsIgnoreCase(targetUser)) {
                activeConversationId = resData.get("conversationId").getAsInt();
                if (beforeId > 0) {
                    view.getMessageListPanel().prependMessages(list, hasMore);
                } else {
                    view.getMessageListPanel().setMessages(list, hasMore);
                }
                if (pendingJumpMessageId > 0) {
                    if (view.getMessageListPanel().scrollToMessage(pendingJumpMessageId)) {
                        cancelPendingJump();
                    } else {
                        int oldestId = view.getMessageListPanel().getOldestMessageId();
                        if (hasMore && remainingJumpPages > 0 && oldestId > pendingJumpMessageId) {
                            remainingJumpPages--;
                            requestHistory(targetUser, oldestId, JUMP_HISTORY_LIMIT);
                        } else {
                            cancelPendingJump();
                        }
                    }
                }
            }
        });
    }

    // SEARCH_PRIVATE_MESSAGES_RESPONSE
    public void onSearchResultsReceived(JsonObject resData) {
        if (resData == null) return;

        String targetUser = resData.has("targetUser") ? resData.get("targetUser").getAsString() : "";
        String keyword = resData.has("keyword") ? resData.get("keyword").getAsString() : "";
        int beforeId = resData.has("beforeId") ? resData.get("beforeId").getAsInt() : 0;
        boolean hasMore = resData.has("hasMore") && resData.get("hasMore").getAsBoolean();
        List<ChatMessage> list = new ArrayList<>();
        if (resData.has("messages") && resData.get("messages").isJsonArray()) {
            for (JsonElement elem : resData.getAsJsonArray("messages")) {
                ChatMessage msg = ChatMessage.fromJson(elem.getAsJsonObject(), currentUsername);
                if (msg != null) {
                    list.add(msg);
                }
            }
        }
        SwingUtilities.invokeLater(() -> {
            String activeUser = view.getCurrentPartnerUsername();
            if (activeUser != null && activeUser.equalsIgnoreCase(targetUser)) {
                view.getSearchPanel().setResults(keyword, list, beforeId, hasMore);
            }
        });
    }

    public void onSearchFailed(String errorMessage) {
        SwingUtilities.invokeLater(() -> view.getSearchPanel().showError(errorMessage));
    }

    // Server xác nhận đã lưu thì mới hiện tin của mình lên khung chat
    public void onSendMessageSuccess(JsonObject msgData) {
        if (msgData == null) return;

        ChatMessage msg = ChatMessage.fromJson(msgData, currentUsername);
        String receiver = msg.getReceiver();
        SwingUtilities.invokeLater(() -> {
            String activeUser = view.getCurrentPartnerUsername();
            if (activeUser != null && activeUser.equalsIgnoreCase(receiver)) {
                activeConversationId = msg.getConversationId();
                view.getMessageListPanel().addMessage(msg);
            }
        });
    }

    // RECEIVE_PRIVATE_MESSAGE: người khác vừa gửi tin tới
    public void onMessageReceived(JsonObject msgData) {
        if (msgData == null) return;

        ChatMessage msg = ChatMessage.fromJson(msgData, currentUsername);
        String sender = msg.getSender();
        SwingUtilities.invokeLater(() -> {
            String activeUser = view.getCurrentPartnerUsername();
            boolean samePartner = activeUser != null && activeUser.equalsIgnoreCase(sender);
            if (samePartner) {
                activeConversationId = msg.getConversationId();
                // Vẫn cập nhật hội thoại ẩn để trở lại tab không bị thiếu tin
                view.getMessageListPanel().addMessage(msg);
            }

            if (samePartner && isWatchingChat()) {
                markMessagesRead(msg.getConversationId());
            } else {
                unreadListener.accept(sender);
            }
        });
    }

    public void onMessageRecalled(JsonObject data) {
        if (data == null) return;
        SwingUtilities.invokeLater(() -> {
            if (data.has("fileId")) FileClientManager.getInstance().recallFile(data.get("fileId").getAsInt());
            int messageId = data.get("messageId").getAsInt();
            view.getInputPanel().cancelEditIfMatches(messageId);
            view.getInputPanel().cancelReplyIfMatches(messageId);
            String partner = view.getCurrentPartnerUsername();
            String sender = data.get("sender").getAsString();
            String receiver = data.get("receiver").getAsString();
            String target = sender.equalsIgnoreCase(currentUsername) ? receiver : sender;
            if (partner != null && partner.equalsIgnoreCase(target)) {
                view.getMessageListPanel().recallMessage(messageId);
                view.getSearchPanel().removeMessage(messageId);
            }
        });
    }

    public void onMessageEdited(JsonObject data) {
        if (data == null) return;
        SwingUtilities.invokeLater(() -> {
            String partner = view.getCurrentPartnerUsername();
            String sender = data.get("sender").getAsString();
            String receiver = data.get("receiver").getAsString();
            String target = sender.equalsIgnoreCase(currentUsername) ? receiver : sender;
            if (partner != null && partner.equalsIgnoreCase(target)) {
                int messageId = data.get("messageId").getAsInt();
                String content = data.get("content").getAsString();
                view.getInputPanel().updateReplyPreviewIfMatches(messageId, content);
                view.getMessageListPanel().editMessage(messageId, content);
                view.getSearchPanel().updateMessage(messageId, content);
            }
        });
    }

    // Người đang chat online/offline thì cập nhật header
    public void onPartnerStatusChanged(String username, String status) {
        String activeUser = view.getCurrentPartnerUsername();
        if (activeUser != null && activeUser.equalsIgnoreCase(username)) {
            SwingUtilities.invokeLater(() -> {
                view.getHeaderPanel().updateStatus(status);
            });
        }
    }
}
