import com.google.gson.JsonObject;
import database.DatabaseManager;
import file_notification.controller.FileClientManager;
import file_notification.handler.FileNotificationHandler;
import group_chat.dao.GroupDAO;
import group_chat.dao.GroupMessageDAO;
import group_chat.handler.GroupChatHandler;
import private_chat.dao.ConversationDAO;
import private_chat.dao.MessageDAO;
import private_chat.handler.PrivateChatHandler;
import private_chat.model.ChatMessage;
import private_chat.view.MessageListPanel;
import testutil.TestSupport;
import testutil.TestSupport.Capture;

import javax.swing.*;
import java.awt.*;
import java.io.PrintWriter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static testutil.TestSupport.*;

/** Thu hồi tin riêng/nhóm và mọi loại tệp, dùng CSDL tạm. */
public class MessageRecallTest {
    public static void main(String[] args) throws Exception {
        TestSupport.initTempDb();
        run();
        System.exit(TestSupport.summary());
    }

    public static void run() throws Exception {
        section("MESSAGE RECALL");
        registerUsers("rc_ann", "rc_bao", "rc_cuong", "rc_out");
        testMigration();
        Map<String, PrintWriter> online = new HashMap<>();
        Capture receiver = new Capture();
        Capture member = new Capture();
        online.put("RC_BAO", receiver.writer);
        online.put("rc_cuong", member.writer);
        int conv = ConversationDAO.getOrCreateConversation("rc_ann", "rc_bao").getId();
        int privateId = MessageDAO.saveMessage(conv, "rc_ann", "Nội dung bí mật").getId();
        int groupId = GroupDAO.createGroup("Recall test", "rc_ann", Arrays.asList("rc_bao", "rc_cuong"));
        int groupMessageId = GroupMessageDAO.saveMessage(groupId, "rc_ann", "Tin nhóm").getId();

        check("private: người khác không được thu hồi", failed(recall(false, privateId, "rc_bao", online)));
        check("private: chưa đăng nhập bị từ chối", failed(recall(false, privateId, null, online)));
        check("private: ID không tồn tại bị từ chối", failed(recall(false, 999999, "rc_ann", online)));
        check("private: request thiếu ID bị từ chối", invalidRecall(false, "{}", online));
        check("group: request ID sai kiểu bị từ chối", invalidRecall(true, "{\"messageId\":\"abc\"}", online));
        check("private: không bị sửa sau yêu cầu trái phép", "Nội dung bí mật".equals(MessageDAO.getMessageById(privateId).getContent()));
        receiver.clear();
        JsonObject recalled = recall(false, privateId, "rc_ann", online);
        check("private: người gửi thu hồi thành công", isStatus(recalled, "RECALL_PRIVATE_MESSAGE_RESPONSE", "SUCCESS"));
        check("private: nội dung cũ bị xóa", "".equals(MessageDAO.getMessageById(privateId).getContent()));
        check("private: thông báo realtime đúng ID, tra username không phân biệt hoa thường",
                receiver.find("PRIVATE_MESSAGE_RECALLED") != null
                && receiver.find("PRIVATE_MESSAGE_RECALLED").getAsJsonObject("data").get("messageId").getAsInt() == privateId);
        check("private: thu hồi lặp bị từ chối", failed(recall(false, privateId, "rc_ann", online)));
        checkHistory(false, conv, groupId, privateId);

        check("group: thành viên khác không được thu hồi", failed(recall(true, groupMessageId, "rc_bao", online)));
        check("group: người ngoài không được thu hồi", failed(recall(true, groupMessageId, "rc_out", online)));
        receiver.clear(); member.clear();
        check("group: người gửi thu hồi thành công", isStatus(recall(true, groupMessageId, "rc_ann", online), "RECALL_GROUP_MESSAGE_RESPONSE", "SUCCESS"));
        check("group: tất cả thành viên online nhận sự kiện", receiver.find("GROUP_MESSAGE_RECALLED") != null && member.find("GROUP_MESSAGE_RECALLED") != null);
        check("group: nội dung cũ bị xóa", "".equals(GroupMessageDAO.getMessageById(groupMessageId).getContent()));
        checkHistory(true, conv, groupId, groupMessageId);

        for (boolean group : new boolean[]{false, true}) {
            for (String type : new String[]{"IMAGE", "AUDIO", "VIDEO", "FILE"}) {
                testResource(group, type, groupId, online);
            }
        }
        int departedMessage = GroupMessageDAO.saveMessage(groupId, "rc_bao", "Tin trước khi rời nhóm").getId();
        GroupDAO.removeMember(groupId, "rc_bao");
        check("group: đã rời nhóm không được thu hồi", failed(recall(true, departedMessage, "rc_bao", online)));
        testClient();
    }

    private static void testMigration() throws Exception {
        int conv = ConversationDAO.getOrCreateConversation("rc_out", "rc_cuong").getId();
        int id = MessageDAO.saveMessage(conv, "rc_out", "Giữ dữ liệu DB cũ").getId();
        try (java.sql.Connection conn = DatabaseManager.getConnection();
                java.sql.Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE messages DROP COLUMN is_recalled");
            stmt.execute("ALTER TABLE group_messages DROP COLUMN is_recalled");
        }
        DatabaseManager.initDatabase();
        DatabaseManager.initDatabase();
        check("migration: thêm cột vào DB cũ, giữ dữ liệu và chạy lại an toàn",
                "Giữ dữ liệu DB cũ".equals(MessageDAO.getMessageById(id).getContent()));
    }

    private static boolean invalidRecall(boolean group, String json, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        String action = group ? "RECALL_GROUP_MESSAGE" : "RECALL_PRIVATE_MESSAGE";
        if (group) GroupChatHandler.handleGroupChatAction(request(action, json), out.writer, "rc_ann", online);
        else PrivateChatHandler.handlePrivateChatAction(request(action, json), out.writer, "rc_ann", online);
        return failed(out.last());
    }

    private static JsonObject recall(boolean group, int id, String username, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        String action = group ? "RECALL_GROUP_MESSAGE" : "RECALL_PRIVATE_MESSAGE";
        JsonObject req = request(action, "{\"messageId\":" + id + "}");
        if (group) GroupChatHandler.handleGroupChatAction(req, out.writer, username, online);
        else PrivateChatHandler.handlePrivateChatAction(req, out.writer, username, online);
        return out.last();
    }

    private static boolean failed(JsonObject response) {
        return response != null && "FAILED".equals(response.get("status").getAsString());
    }

    private static void checkHistory(boolean group, int conv, int groupId, int messageId) {
        Capture out = new Capture();
        if (group) GroupChatHandler.handleGroupChatAction(request("GET_GROUP_HISTORY", "{\"groupId\":" + groupId + "}"), out.writer, "rc_cuong", new HashMap<>());
        else PrivateChatHandler.handlePrivateChatAction(request("GET_CHAT_HISTORY", "{\"targetUser\":\"rc_ann\"}"), out.writer, "rc_bao", new HashMap<>());
        JsonObject msg = out.last().getAsJsonObject("data").getAsJsonArray("messages").get(0).getAsJsonObject();
        check((group ? "group" : "private") + ": lịch sử giữ ID và trạng thái thu hồi",
                msg.get("id").getAsInt() == messageId && msg.get("isRecalled").getAsBoolean() && "".equals(msg.get("content").getAsString()));
        // Đọc một trang cũ phải giữ trạng thái (không lọc bỏ tin đã thu hồi).
        if (group) {
            check("group: phân trang giữ tin đã thu hồi", GroupChatHandler.messageToJson(GroupMessageDAO.getHistory(groupId, messageId + 1, 1).get(0)).get("isRecalled").getAsBoolean());
        } else {
            check("private: phân trang giữ ID tin đã thu hồi", MessageDAO.getMessagesByConversationId(conv, messageId + 1, 1).get(0).getId() == messageId);
        }
    }

    private static void testResource(boolean group, String type, int groupId, Map<String, PrintWriter> online) {
        String label = (group ? "group " : "private ") + type;
        JsonObject data = new JsonObject();
        data.addProperty(group ? "groupId" : "receiver", group ? String.valueOf(groupId) : "rc_bao");
        data.addProperty("fileName", "test.bin");
        data.addProperty("fileType", type);
        data.addProperty("base64Data", Base64.getEncoder().encodeToString(new byte[]{1, 2, 3}));
        Capture upload = new Capture();
        JsonObject req = new JsonObject();
        req.addProperty("action", group ? "SEND_GROUP_FILE" : "SEND_FILE");
        req.add("data", data);
        FileNotificationHandler.handleFileNotificationAction(req, upload.writer, "rc_ann", online);
        JsonObject saved = upload.last().getAsJsonObject("data");
        int fileId = saved.get("fileId").getAsInt();
        int messageId = saved.get("id").getAsInt();
        check(label + ": tải được trước thu hồi", isStatus(download(fileId, "rc_bao", online), "DOWNLOAD_FILE_RESPONSE", "SUCCESS"));
        check(label + ": người ngoài không tải được", failed(download(fileId, "rc_out", online)));
        JsonObject res = recall(group, messageId, "rc_ann", online);
        check(label + ": thu hồi thành công và trả fileId", "SUCCESS".equals(res.get("status").getAsString()) && res.getAsJsonObject("data").get("fileId").getAsInt() == fileId);
        check(label + ": người nhận không tải lại được", failed(download(fileId, "rc_bao", online)));
        check(label + ": người gửi không tải lại được", failed(download(fileId, "rc_ann", online)));
    }

    private static JsonObject download(int fileId, String user, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        FileNotificationHandler.handleFileNotificationAction(request("DOWNLOAD_FILE", "{\"fileId\":" + fileId + "}"), out.writer, user, online);
        return out.last();
    }

    private static boolean containsText(Component component, String text) {
        if (component instanceof JLabel && ((JLabel) component).getText().contains(text)) return true;
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) if (containsText(child, text)) return true;
        }
        return false;
    }

    private static void testClient() throws Exception {
        AtomicBoolean callback = new AtomicBoolean();
        SwingUtilities.invokeAndWait(() -> {
            JsonObject data = request("dummy", "{\"id\":42,\"sender\":\"rc_ann\",\"content\":\"old text\",\"isRecalled\":true}").getAsJsonObject("data");
            ChatMessage recalled = ChatMessage.fromJson(data, "rc_ann");
            MessageListPanel panel = new MessageListPanel();
            panel.setMessages(Collections.singletonList(recalled), false);
            check("client: lịch sử render dòng thu hồi", containsText(panel, "Tin nhắn đã được thu hồi") && !containsText(panel, "old text"));
            ChatMessage original = new ChatMessage(43, 1, "rc_ann", "rc_bao", "secret", "", true, false);
            panel.clearMessages();
            panel.recallMessage(43); // Sự kiện đến trước phản hồi lịch sử.
            panel.setMessages(Collections.singletonList(original), false);
            check("client: lịch sử đến muộn không hiện lại nội dung", original.isRecalled() && containsText(panel, "Tin nhắn đã được thu hồi"));
            FileClientManager manager = FileClientManager.getInstance();
            manager.resetSession();
            manager.cacheFileBytes(654321, new byte[]{1});
            manager.getFileData(654321, bytes -> callback.set(true)); // Callback đang chờ EDT.
            manager.recallFile(654321);
            JsonObject late = new JsonObject();
            late.addProperty("fileId", 654321);
            late.addProperty("base64Data", "AQ==");
            manager.onDownloadResponse(late);
        });
        SwingUtilities.invokeAndWait(() -> check("client: thu hồi hủy cache và callback đến muộn", !callback.get()));
        FileClientManager.getInstance().resetSession();
    }
}
