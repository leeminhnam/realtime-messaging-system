import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import database.DatabaseManager;
import file_notification.handler.FileNotificationHandler;
import group_chat.dao.GroupDAO;
import group_chat.dao.GroupMessageDAO;
import group_chat.handler.GroupChatHandler;
import private_chat.dao.ConversationDAO;
import private_chat.dao.MessageDAO;
import private_chat.handler.PrivateChatHandler;
import private_chat.model.ChatMessage;
import private_chat.view.ChatInputPanel;
import private_chat.view.MessageListPanel;
import testutil.TestSupport;
import testutil.TestSupport.Capture;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.io.PrintWriter;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static testutil.TestSupport.*;

public class MessageReplyTest {
    public static void main(String[] args) throws Exception {
        TestSupport.initTempDb();
        run();
        System.exit(TestSupport.summary());
    }

    public static void run() throws Exception {
        section("MESSAGE REPLY");
        registerUsers("rp_ann", "rp_bao", "rp_cuong", "rp_stranger");
        testMigration();

        Map<String, PrintWriter> online = new HashMap<>();
        Capture baoCap = new Capture();
        Capture cuongCap = new Capture();
        online.put("rp_bao", baoCap.writer);
        online.put("rp_cuong", cuongCap.writer);

        int convAB = ConversationDAO.getOrCreateConversation("rp_ann", "rp_bao").getId();
        int convAC = ConversationDAO.getOrCreateConversation("rp_ann", "rp_cuong").getId();
        int origPrivateId = MessageDAO.saveMessage(convAB, "rp_ann", "Tối nay mấy giờ họp nhóm?").getId();
        int otherConvMsgId = MessageDAO.saveMessage(convAC, "rp_cuong", "Tin nhắn của hội thoại khác").getId();
        int recalledPrivateId = MessageDAO.saveMessage(convAB, "rp_ann", "Tin sẽ bị thu hồi").getId();
        MessageDAO.recallMessage(recalledPrivateId, "rp_ann");

        // --- Private reply validation ---
        check("private reply: ID sai kiểu (chuỗi) bị từ chối",
                failed(sendPrivateRaw("rp_bao", "{\"receiver\":\"rp_ann\",\"content\":\"ok\",\"replyToMessageId\":\"abc\"}", online)));
        check("private reply: ID <= 0 bị từ chối",
                failed(sendPrivateRaw("rp_bao", "{\"receiver\":\"rp_ann\",\"content\":\"ok\",\"replyToMessageId\":0}", online))
                && failed(sendPrivateRaw("rp_bao", "{\"receiver\":\"rp_ann\",\"content\":\"ok\",\"replyToMessageId\":-3}", online)));
        check("private reply: ID số thập phân bị từ chối",
                failed(sendPrivateRaw("rp_bao", "{\"receiver\":\"rp_ann\",\"content\":\"ok\",\"replyToMessageId\":1.5}", online)));
        check("private reply: ID không tồn tại bị từ chối",
                failed(sendPrivate("rp_bao", "rp_ann", "ok", 999999, online)));
        check("private reply: không được trả lời tin nhắn từ hội thoại khác",
                failed(sendPrivate("rp_bao", "rp_ann", "Trả lời chéo", otherConvMsgId, online)));
        check("private reply: không tự tạo hội thoại mới khi reply ID không hợp lệ",
                failed(sendPrivate("rp_stranger", "rp_bao", "Trả lời lạ", origPrivateId, online))
                && ConversationDAO.findConversation("rp_stranger", "rp_bao") == null);
        check("private reply: không được trả lời tin nhắn đã thu hồi",
                failed(sendPrivate("rp_bao", "rp_ann", "Trả lời tin thu hồi", recalledPrivateId, online)));

        // --- Private reply happy path ---
        baoCap.clear();
        JsonObject replyRes = sendPrivate("rp_ann", "rp_bao", "8 giờ tối nhé!", origPrivateId, online);
        int replyPrivateId = replyRes.getAsJsonObject("data").get("id").getAsInt();
        JsonObject replyData = replyRes.getAsJsonObject("data");
        check("private reply: gửi thành công kèm đầy đủ thông tin tin nhắn gốc",
                isStatus(replyRes, "SEND_PRIVATE_MESSAGE_RESPONSE", "SUCCESS")
                && replyData.get("replyToMessageId").getAsInt() == origPrivateId
                && "rp_ann".equals(replyData.get("replyToSender").getAsString())
                && "Tối nay mấy giờ họp nhóm?".equals(replyData.get("replyToContent").getAsString())
                && !replyData.get("replyToRecalled").getAsBoolean());

        JsonObject realtimePrivate = baoCap.find("RECEIVE_PRIVATE_MESSAGE");
        check("private reply: người nhận online nhận RECEIVE_PRIVATE_MESSAGE kèm thông tin trả lời",
                realtimePrivate != null
                && realtimePrivate.getAsJsonObject("data").get("id").getAsInt() == replyPrivateId
                && realtimePrivate.getAsJsonObject("data").get("replyToMessageId").getAsInt() == origPrivateId
                && "Tối nay mấy giờ họp nhóm?".equals(realtimePrivate.getAsJsonObject("data").get("replyToContent").getAsString()));

        // Kiểm tra lịch sử và phân trang
        JsonObject privHistMsg = findInHistory(false, "rp_ann", 0, "rp_bao", replyPrivateId);
        check("private reply: GET_CHAT_HISTORY giữ đầy đủ thông tin trả lời",
                privHistMsg != null
                && privHistMsg.get("replyToMessageId").getAsInt() == origPrivateId
                && "Tối nay mấy giờ họp nhóm?".equals(privHistMsg.get("replyToContent").getAsString()));
        check("private reply: phân trang giữ replyToMessageId",
                MessageDAO.getMessagesByConversationId(convAB, replyPrivateId + 1, 1).get(0).getReplyToMessageId() == origPrivateId);

        // Sửa tin nhắn gốc -> lịch sử của tin trả lời phản ánh nội dung mới
        MessageDAO.editMessage(origPrivateId, "rp_ann", "Tối nay 9 giờ họp nhé?");
        JsonObject afterEditPriv = findInHistory(false, "rp_ann", 0, "rp_bao", replyPrivateId);
        check("private reply: sửa tin gốc cập nhật replyToContent trong lịch sử",
                afterEditPriv != null
                && "Tối nay 9 giờ họp nhé?".equals(afterEditPriv.get("replyToContent").getAsString()));

        // Thu hồi tin nhắn gốc -> lịch sử của tin trả lời đánh dấu replyToRecalled=true và xóa replyToContent
        MessageDAO.recallMessage(origPrivateId, "rp_ann");
        JsonObject afterRecallOrig = findInHistory(false, "rp_ann", 0, "rp_bao", replyPrivateId);
        check("private reply: thu hồi tin gốc chuyển replyToRecalled=true và làm rỗng replyToContent",
                afterRecallOrig != null
                && afterRecallOrig.get("replyToRecalled").getAsBoolean()
                && "".equals(afterRecallOrig.get("replyToContent").getAsString()));

        // Thu hồi chính tin nhắn trả lời -> ẩn thông tin reply
        MessageDAO.recallMessage(replyPrivateId, "rp_ann");
        JsonObject afterRecallReply = findInHistory(false, "rp_ann", 0, "rp_bao", replyPrivateId);
        check("private reply: thu hồi chính tin trả lời ẩn thông tin trích dẫn",
                afterRecallReply != null
                && afterRecallReply.get("isRecalled").getAsBoolean()
                && !afterRecallReply.has("replyToMessageId"));

        // --- Private file reply ---
        int targetForFile = MessageDAO.saveMessage(convAB, "rp_bao", "Gửi mình file báo cáo nhé").getId();
        check("private file reply: ID trả lời không hợp lệ bị từ chối",
                failed(sendFile(false, "rp_bao", 0, "report.pdf", "FILE", "rp_ann", 999999, online)));

        baoCap.clear();
        JsonObject privFileReply = sendFile(false, "rp_bao", 0, "report.pdf", "FILE", "rp_ann", targetForFile, online);
        check("private file reply: gửi tệp kèm replyToMessageId thành công và đẩy realtime",
                isStatus(privFileReply, "SEND_FILE_RESPONSE", "SUCCESS")
                && privFileReply.getAsJsonObject("data").get("replyToMessageId").getAsInt() == targetForFile
                && "Gửi mình file báo cáo nhé".equals(privFileReply.getAsJsonObject("data").get("replyToContent").getAsString())
                && baoCap.find("RECEIVE_PRIVATE_MESSAGE") != null
                && baoCap.find("RECEIVE_PRIVATE_MESSAGE").getAsJsonObject("data").get("replyToMessageId").getAsInt() == targetForFile);

        int fileMsgId = privFileReply.getAsJsonObject("data").get("id").getAsInt();
        JsonObject replyToFile = sendPrivate("rp_bao", "rp_ann", "Đã nhận được file!", fileMsgId, online);
        check("private reply: trả lời tin nhắn tệp giữ nội dung JSON media trong replyToContent",
                isStatus(replyToFile, "SEND_PRIVATE_MESSAGE_RESPONSE", "SUCCESS")
                && replyToFile.getAsJsonObject("data").get("replyToMessageId").getAsInt() == fileMsgId
                && replyToFile.getAsJsonObject("data").get("replyToContent").getAsString().contains("report.pdf"));

        // --- Group reply validation & happy path ---
        int group1 = GroupDAO.createGroup("Reply Group 1", "rp_ann", Arrays.asList("rp_bao", "rp_cuong"));
        int group2 = GroupDAO.createGroup("Reply Group 2", "rp_ann", Arrays.asList("rp_bao", "rp_cuong"));
        int grpOrigId = GroupMessageDAO.saveMessage(group1, "rp_ann", "Mọi người nhớ nộp slide").getId();
        int grpOtherId = GroupMessageDAO.saveMessage(group2, "rp_ann", "Tin ở nhóm khác").getId();
        int grpRecalledId = GroupMessageDAO.saveMessage(group1, "rp_ann", "Tin nhóm sẽ thu hồi").getId();
        GroupMessageDAO.recallMessage(grpRecalledId, "rp_ann");

        check("group reply: ID sai kiểu bị từ chối",
                failed(sendGroupRaw("rp_bao", "{\"groupId\":" + group1 + ",\"content\":\"ok\",\"replyToMessageId\":\"bad\"}", online)));
        check("group reply: ID <= 0 bị từ chối",
                failed(sendGroupRaw("rp_bao", "{\"groupId\":" + group1 + ",\"content\":\"ok\",\"replyToMessageId\":0}", online)));
        check("group reply: không được trả lời tin nhắn của nhóm khác",
                failed(sendGroup("rp_bao", group1, "Trả lời chéo nhóm", grpOtherId, online)));
        check("group reply: không được trả lời tin nhắn đã thu hồi",
                failed(sendGroup("rp_bao", group1, "Trả lời tin thu hồi", grpRecalledId, online)));
        check("group reply: người ngoài nhóm bị từ chối",
                failed(sendGroup("rp_stranger", group1, "Gửi lậu", grpOrigId, online)));

        baoCap.clear();
        cuongCap.clear();
        JsonObject grpReplyRes = sendGroup("rp_ann", group1, "Mình vừa cập nhật slide xong!", grpOrigId, online);
        int grpReplyId = grpReplyRes.getAsJsonObject("data").get("id").getAsInt();
        check("group reply: gửi thành công kèm thông tin tin nhắn gốc",
                isStatus(grpReplyRes, "SEND_GROUP_MESSAGE_RESPONSE", "SUCCESS")
                && grpReplyRes.getAsJsonObject("data").get("replyToMessageId").getAsInt() == grpOrigId
                && "Mọi người nhớ nộp slide".equals(grpReplyRes.getAsJsonObject("data").get("replyToContent").getAsString()));
        check("group reply: tất cả thành viên online nhận RECEIVE_GROUP_MESSAGE kèm thông tin trả lời",
                baoCap.find("RECEIVE_GROUP_MESSAGE") != null
                && cuongCap.find("RECEIVE_GROUP_MESSAGE") != null
                && baoCap.find("RECEIVE_GROUP_MESSAGE").getAsJsonObject("data").get("replyToMessageId").getAsInt() == grpOrigId
                && cuongCap.find("RECEIVE_GROUP_MESSAGE").getAsJsonObject("data").get("replyToMessageId").getAsInt() == grpOrigId);

        JsonObject grpHistMsg = findInHistory(true, "", group1, "rp_bao", grpReplyId);
        check("group reply: GET_GROUP_HISTORY giữ thông tin trả lời",
                grpHistMsg != null
                && grpHistMsg.get("replyToMessageId").getAsInt() == grpOrigId
                && "Mọi người nhớ nộp slide".equals(grpHistMsg.get("replyToContent").getAsString()));

        GroupMessageDAO.editMessage(grpOrigId, "rp_ann", "Mọi người nộp slide trước 22h");
        JsonObject grpAfterEdit = findInHistory(true, "", group1, "rp_bao", grpReplyId);
        check("group reply: sửa tin gốc cập nhật replyToContent trong lịch sử nhóm",
                grpAfterEdit != null
                && "Mọi người nộp slide trước 22h".equals(grpAfterEdit.get("replyToContent").getAsString()));

        GroupMessageDAO.recallMessage(grpOrigId, "rp_ann");
        JsonObject grpAfterRecall = findInHistory(true, "", group1, "rp_bao", grpReplyId);
        check("group reply: thu hồi tin gốc cập nhật replyToRecalled=true trong lịch sử nhóm",
                grpAfterRecall != null
                && grpAfterRecall.get("replyToRecalled").getAsBoolean()
                && "".equals(grpAfterRecall.get("replyToContent").getAsString()));

        // Group file reply
        int grpFileTarget = GroupMessageDAO.saveMessage(group1, "rp_bao", "Gửi ảnh demo lên nhóm đi").getId();
        check("group file reply: ID không thuộc nhóm bị từ chối",
                failed(sendFile(true, "", group1, "demo.png", "IMAGE", "rp_ann", grpOtherId, online)));
        baoCap.clear();
        JsonObject grpFileReply = sendFile(true, "", group1, "demo.png", "IMAGE", "rp_ann", grpFileTarget, online);
        check("group file reply: gửi tệp nhóm kèm replyToMessageId thành công",
                isStatus(grpFileReply, "SEND_GROUP_FILE_RESPONSE", "SUCCESS")
                && grpFileReply.getAsJsonObject("data").get("replyToMessageId").getAsInt() == grpFileTarget
                && baoCap.find("RECEIVE_GROUP_MESSAGE") != null
                && baoCap.find("RECEIVE_GROUP_MESSAGE").getAsJsonObject("data").get("replyToMessageId").getAsInt() == grpFileTarget);

        testClient();
    }

    private static void testMigration() throws Exception {
        int conv = ConversationDAO.getOrCreateConversation("rp_ann", "rp_stranger").getId();
        int id = MessageDAO.saveMessage(conv, "rp_ann", "Tin DB cũ trước khi có reply").getId();
        try (java.sql.Connection conn = DatabaseManager.getConnection();
                java.sql.Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE messages DROP COLUMN reply_to_message_id");
            stmt.execute("ALTER TABLE group_messages DROP COLUMN reply_to_message_id");
        }
        DatabaseManager.initDatabase();
        DatabaseManager.initDatabase();
        check("migration: thêm cột reply_to_message_id vào DB cũ, giữ dữ liệu và chạy lại an toàn",
                "Tin DB cũ trước khi có reply".equals(MessageDAO.getMessageById(id).getContent())
                && MessageDAO.getMessageById(id).getReplyToMessageId() == null);
    }

    private static JsonObject sendPrivate(String sender, String receiver, String content, int replyToId,
            Map<String, PrintWriter> online) {
        JsonObject data = new JsonObject();
        data.addProperty("receiver", receiver);
        data.addProperty("content", content);
        if (replyToId > 0) data.addProperty("replyToMessageId", replyToId);
        JsonObject req = new JsonObject();
        req.addProperty("action", "SEND_PRIVATE_MESSAGE");
        req.add("data", data);
        Capture out = new Capture();
        PrivateChatHandler.handlePrivateChatAction(req, out.writer, sender, online);
        return out.last();
    }

    private static JsonObject sendPrivateRaw(String sender, String dataJson, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        PrivateChatHandler.handlePrivateChatAction(request("SEND_PRIVATE_MESSAGE", dataJson), out.writer, sender, online);
        return out.last();
    }

    private static JsonObject sendGroup(String sender, int groupId, String content, int replyToId,
            Map<String, PrintWriter> online) {
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        data.addProperty("content", content);
        if (replyToId > 0) data.addProperty("replyToMessageId", replyToId);
        JsonObject req = new JsonObject();
        req.addProperty("action", "SEND_GROUP_MESSAGE");
        req.add("data", data);
        Capture out = new Capture();
        GroupChatHandler.handleGroupChatAction(req, out.writer, sender, online);
        return out.last();
    }

    private static JsonObject sendGroupRaw(String sender, String dataJson, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        GroupChatHandler.handleGroupChatAction(request("SEND_GROUP_MESSAGE", dataJson), out.writer, sender, online);
        return out.last();
    }

    private static JsonObject sendFile(boolean group, String receiver, int groupId, String fileName, String fileType,
            String sender, int replyToId, Map<String, PrintWriter> online) {
        JsonObject data = new JsonObject();
        if (group) data.addProperty("groupId", groupId);
        else data.addProperty("receiver", receiver);
        data.addProperty("fileName", fileName);
        data.addProperty("fileType", fileType);
        data.addProperty("base64Data", Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4}));
        if (replyToId > 0) data.addProperty("replyToMessageId", replyToId);
        JsonObject req = new JsonObject();
        req.addProperty("action", group ? "SEND_GROUP_FILE" : "SEND_FILE");
        req.add("data", data);
        Capture out = new Capture();
        FileNotificationHandler.handleFileNotificationAction(req, out.writer, sender, online);
        return out.last();
    }

    private static JsonObject findInHistory(boolean group, String targetUser, int groupId, String caller, int messageId) {
        Capture out = new Capture();
        if (group) {
            GroupChatHandler.handleGroupChatAction(
                    request("GET_GROUP_HISTORY", "{\"groupId\":" + groupId + "}"), out.writer, caller, new HashMap<>());
        } else {
            PrivateChatHandler.handlePrivateChatAction(
                    request("GET_CHAT_HISTORY", "{\"targetUser\":\"" + targetUser + "\"}"), out.writer, caller, new HashMap<>());
        }
        JsonArray arr = out.last().getAsJsonObject("data").getAsJsonArray("messages");
        for (int i = 0; i < arr.size(); i++) {
            JsonObject obj = arr.get(i).getAsJsonObject();
            if (obj.get("id").getAsInt() == messageId) return obj;
        }
        return null;
    }

    private static boolean failed(JsonObject response) {
        return response != null && "FAILED".equals(response.get("status").getAsString());
    }

    private static boolean containsText(Component component, String text) {
        if (component instanceof JLabel && ((JLabel) component).getText() != null
                && ((JLabel) component).getText().contains(text)) {
            return true;
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                if (containsText(child, text)) return true;
            }
        }
        return false;
    }

    private static JLabel findLabelWithText(Component component, String text) {
        if (component instanceof JLabel && ((JLabel) component).getText() != null
                && ((JLabel) component).getText().contains(text)) {
            return (JLabel) component;
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                JLabel found = findLabelWithText(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void testClient() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // 1. ChatMessage.fromJson đọc đúng reply và format media preview
            JsonObject replyJson = request("dummy",
                    "{\"id\":202,\"sender\":\"rp_bao\",\"content\":\"Đồng ý luôn\",\"sentAt\":\"2026-12-04 11:00:00\","
                            + "\"replyToMessageId\":201,\"replyToSender\":\"rp_ann\",\"replyToSenderFullName\":\"An Nguyễn\","
                            + "\"replyToContent\":\"Đi ăn trưa không?\",\"replyToRecalled\":false}")
                    .getAsJsonObject("data");
            ChatMessage replyMsg = ChatMessage.fromJson(replyJson, "rp_ann");
            check("client reply: fromJson parse đủ thông tin và nhận diện replyToIsMine",
                    replyMsg.hasReply()
                    && replyMsg.getReplyToMessageId() == 201
                    && replyMsg.isReplyToMine()
                    && "Bạn".equals(replyMsg.getReplyToDisplaySender())
                    && "Đi ăn trưa không?".equals(replyMsg.getReplyPreviewText(60)));

            ChatMessage replyFromOther = ChatMessage.fromJson(replyJson, "rp_cuong");
            check("client reply: hiển thị họ tên người gửi gốc khi không phải mình",
                    !replyFromOther.isReplyToMine()
                    && "An Nguyễn".equals(replyFromOther.getReplyToDisplaySender()));

            String imgMediaJson = "{\"isMedia\":true,\"fileId\":7,\"fileType\":\"IMAGE\",\"fileName\":\"anh_nhom.png\",\"fileSize\":1234,\"duration\":0}";
            check("client reply: formatContentPreview hiển thị gọn gàng cho tin media",
                    "[Hình ảnh] anh_nhom.png".equals(ChatMessage.formatContentPreview(imgMediaJson, 60)));

            // 2. Render trong MessageListPanel + cập nhật live khi tin gốc bị sửa / thu hồi + click nhảy tới tin gốc
            ChatMessage orig = new ChatMessage(201, 1, "rp_ann", "rp_bao", "Đi ăn trưa không?", "2026-12-04 10:59:00", true, true);
            MessageListPanel listPanel = new MessageListPanel();
            AtomicInteger jumpedTo = new AtomicInteger(0);
            listPanel.setReplyClickListener(jumpedTo::set);
            listPanel.setMessages(Arrays.asList(orig, replyMsg), false);

            check("client reply: bong bóng hiển thị khối trích dẫn tin nhắn gốc",
                    containsText(listPanel, "↩ Bạn") && containsText(listPanel, "Đi ăn trưa không?"));

            JLabel quoteLabel = findLabelWithText(listPanel, "↩ Bạn");
            check("client reply: bấm chuột trái vào trích dẫn phát sự kiện nhảy tới đúng messageId gốc",
                    quoteLabel != null);
            if (quoteLabel != null) {
                quoteLabel.dispatchEvent(new MouseEvent(quoteLabel, MouseEvent.MOUSE_CLICKED,
                        System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
            }
            check("client reply: replyClickListener nhận đúng ID tin nhắn gốc",
                    jumpedTo.get() == 201);

            listPanel.editMessage(201, "Đi ăn phở không?");
            check("client reply: sửa tin gốc cập nhật live nội dung trích dẫn trong bong bóng trả lời",
                    "Đi ăn phở không?".equals(replyMsg.getReplyToContent())
                    && containsText(listPanel, "Đi ăn phở không?"));

            // Kiểm tra đồng bộ tên người gửi trong khối trích dẫn khi đổi hồ sơ (d073777)
            MessageListPanel otherList = new MessageListPanel();
            otherList.setMessages(Collections.singletonList(replyFromOther), false);
            otherList.updateSenderName("rp_ann", "An Trần Mới");
            check("client reply: đổi tên hồ sơ cập nhật live tên trong khối trích dẫn",
                    "An Trần Mới".equals(replyFromOther.getReplyToDisplaySender())
                    && containsText(otherList, "↩ An Trần Mới"));

            listPanel.recallMessage(201);
            check("client reply: thu hồi tin gốc cập nhật live trích dẫn thành Tin nhắn đã được thu hồi",
                    replyMsg.isReplyToRecalled()
                    && containsText(listPanel, "Tin nhắn đã được thu hồi"));

            // 3. ChatInputPanel: startReply, chuyển đổi qua lại với startEdit, cancelReplyIfMatches, updateReplyPreviewIfMatches
            ChatInputPanel input = new ChatInputPanel();
            ChatMessage msgA = new ChatMessage(301, 1, "rp_bao", "rp_ann", "Tin nhắn cần trả lời", "", false, false);
            ChatMessage msgB = new ChatMessage(302, 1, "rp_ann", "rp_bao", "Tin nhắn của mình", "", true, false);
            input.startReply(msgA, "Bảo Trần");
            check("client reply: ChatInputPanel vào chế độ trả lời đúng ID và hiển thị tên",
                    input.isReplying() && input.getReplyingMessageId() == 301
                    && containsText(input, "Bảo Trần") && containsText(input, "Tin nhắn cần trả lời"));

            input.updateReplyPreviewIfMatches(301, "Tin nhắn đã được sửa");
            check("client reply: updateReplyPreviewIfMatches cập nhật thanh xem trước",
                    containsText(input, "Tin nhắn đã được sửa"));

            input.updateReplySenderIfMatches("rp_bao", "Bảo Lê Mới");
            check("client reply: updateReplySenderIfMatches cập nhật tên người được trả lời",
                    containsText(input, "Bảo Lê Mới"));

            input.startEdit(msgB);
            check("client reply: vào chế độ sửa sẽ tự hủy chế độ trả lời",
                    input.isEditing() && !input.isReplying());

            input.startReply(msgA);
            check("client reply: vào chế độ trả lời sẽ tự hủy chế độ sửa",
                    input.isReplying() && !input.isEditing());

            input.cancelReplyIfMatches(999);
            check("client reply: cancelReplyIfMatches khác ID giữ nguyên", input.isReplying());
            input.cancelReplyIfMatches(301);
            check("client reply: cancelReplyIfMatches trùng ID thoát chế độ trả lời", !input.isReplying());
        });
    }
}
