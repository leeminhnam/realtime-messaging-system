package private_chat.dao;

import database.DatabaseManager;
import private_chat.model.Conversation;
import private_chat.model.Message;
import util.MessageSearchUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MessageDAO {
    private static final String SELECT_MESSAGE = "SELECT m.id, m.conversation_id, m.sender_username, m.content, m.sent_at, "
            + "m.is_read, m.is_recalled, m.is_edited, m.reply_to_message_id, "
            + "r.sender_username AS reply_sender_username, ru.full_name AS reply_sender_full_name, "
            + "r.content AS reply_content, r.is_recalled AS reply_is_recalled "
            + "FROM messages m "
            + "LEFT JOIN messages r ON r.id = m.reply_to_message_id "
            + "LEFT JOIN users ru ON ru.username = r.sender_username ";

    // Lưu tin và cập nhật updated_at của hội thoại
    public static Message saveMessage(int conversationId, String senderUsername, String content) {
        return saveMessage(conversationId, senderUsername, content, null);
    }

    // Lưu tin (có thể kèm reply_to_message_id) và cập nhật updated_at của hội thoại
    public static Message saveMessage(int conversationId, String senderUsername, String content, Integer replyToMessageId) {
        String insertSQL = "INSERT INTO messages(conversation_id, sender_username, content, sent_at, reply_to_message_id) "
                + "VALUES(?, ?, ?, datetime('now', 'localtime'), ?)";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(insertSQL, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, conversationId);
            pstmt.setString(2, senderUsername);
            pstmt.setString(3, content);
            if (replyToMessageId != null && replyToMessageId > 0) {
                pstmt.setInt(4, replyToMessageId);
            } else {
                pstmt.setNull(4, Types.INTEGER);
            }

            int affected = pstmt.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = pstmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        int generatedId = rs.getInt(1);

                        // Cập nhật updated_at của conversation
                        ConversationDAO.updateLastActivity(conversationId);

                        return getMessageById(generatedId);
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi lưu tin nhắn: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    // Lấy tin nhắn theo id
    public static Message getMessageById(int id) {
        String sql = SELECT_MESSAGE + "WHERE m.id = ?";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return readMessage(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi lấy tin nhắn theo ID: " + e.getMessage());
        }
        return null;
    }

    // Lấy N tin mới nhất, trả về theo thứ tự cũ đến mới
    public static List<Message> getMessagesByConversationId(int conversationId, int limit) {
        return getMessagesByConversationId(conversationId, 0, limit);
    }

    // Lấy N tin ngay trước tin beforeId (beforeId <= 0 là lấy tin mới nhất), trả về theo thứ tự cũ đến mới
    public static List<Message> getMessagesByConversationId(int conversationId, int beforeId, int limit) {
        List<Message> list = new ArrayList<>();
        int upperId = beforeId > 0 ? beforeId : Integer.MAX_VALUE;

        String sql = "SELECT * FROM ("
                + SELECT_MESSAGE
                + "WHERE m.conversation_id = ? AND m.id < ? "
                + "ORDER BY m.id DESC "
                + "LIMIT ?"
                + ") sub ORDER BY id ASC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setInt(2, upperId);
            pstmt.setInt(3, limit);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(readMessage(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi lấy tin nhắn theo conversationId: " + e.getMessage());
        }
        return list;
    }

    // Tìm tin nhắn khớp từ khóa trong hội thoại
    public static List<Message> searchMessages(int conversationId, String keyword, int limit) {
        return searchMessages(conversationId, keyword, 0, limit);
    }

    public static List<Message> searchMessages(int conversationId, String keyword, int beforeId, int limit) {
        List<Message> list = new ArrayList<>();
        String normalized = MessageSearchUtil.normalizeKeyword(keyword);
        if (conversationId <= 0 || normalized.isEmpty() || limit <= 0) {
            return list;
        }

        int upperId = beforeId > 0 ? beforeId : Integer.MAX_VALUE;
        String sql = SELECT_MESSAGE
                + "WHERE m.conversation_id = ? AND m.id < ? AND m.is_recalled = 0 "
                + "ORDER BY m.id DESC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setInt(2, upperId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String content = rs.getString("content");
                    if (MessageSearchUtil.matches(content, normalized)) {
                        list.add(readMessage(rs));
                        if (list.size() >= limit) {
                            break;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi tìm kiếm tin nhắn: " + e.getMessage());
        }
        return list;
    }

    private static Message readMessage(ResultSet rs) throws SQLException {
        boolean isRecalled = rs.getInt("is_recalled") == 1;
        int rawReplyId = rs.getInt("reply_to_message_id");
        Integer replyToMessageId = (!isRecalled && !rs.wasNull() && rawReplyId > 0) ? rawReplyId : null;
        String replySender = null;
        String replySenderFullName = null;
        String replyContent = null;
        Boolean replyRecalled = null;
        if (replyToMessageId != null) {
            replySender = rs.getString("reply_sender_username");
            String fullName = rs.getString("reply_sender_full_name");
            replySenderFullName = (fullName != null && !fullName.isEmpty()) ? fullName : replySender;
            boolean parentMissing = replySender == null;
            boolean parentRecalled = parentMissing || rs.getInt("reply_is_recalled") == 1;
            replyRecalled = parentRecalled;
            replyContent = parentRecalled ? "" : rs.getString("reply_content");
            if (replySender == null) {
                replySender = "";
                replySenderFullName = "";
            }
        }
        return new Message(
                rs.getInt("id"),
                rs.getInt("conversation_id"),
                rs.getString("sender_username"),
                rs.getString("content"),
                rs.getString("sent_at"),
                rs.getInt("is_read") == 1,
                isRecalled,
                rs.getInt("is_edited") == 1,
                replyToMessageId,
                replySender,
                replySenderFullName,
                replyContent,
                replyRecalled);
    }

    // Lịch sử giữa hai người, chưa có hội thoại thì tạo
    public static List<Message> getMessagesBetweenUsers(String userA, String userB, int limit) {
        Conversation conv = ConversationDAO.getOrCreateConversation(userA, userB);
        if (conv == null) {
            return new ArrayList<>();
        }
        return getMessagesByConversationId(conv.getId(), limit);
    }

    // Điều kiện nằm ngay trong UPDATE để hai yêu cầu thu hồi không cùng thành công.
    public static boolean recallMessage(int messageId, String senderUsername) {
        String sql = "UPDATE messages SET content = '', is_recalled = 1 "
                + "WHERE id = ? AND sender_username = ? AND is_recalled = 0";
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, messageId);
            pstmt.setString(2, senderUsername);
            return pstmt.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi thu hồi tin nhắn: " + e.getMessage());
            return false;
        }
    }

    public static boolean editMessage(int messageId, String senderUsername, String newContent) {
        String sql = "UPDATE messages SET content = ?, is_edited = 1 "
                + "WHERE id = ? AND sender_username = ? AND is_recalled = 0";
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newContent);
            pstmt.setInt(2, messageId);
            pstmt.setString(3, senderUsername);
            return pstmt.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi sửa tin nhắn: " + e.getMessage());
            return false;
        }
    }

    // Chỉ đánh dấu tin do người kia gửi
    public static int markMessagesAsRead(int conversationId, String readerUsername) {
        String sql = "UPDATE messages SET is_read = 1 "
                + "WHERE conversation_id = ? AND sender_username != ? AND is_read = 0";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setString(2, readerUsername);
            return pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi đánh dấu tin nhắn đã đọc: " + e.getMessage());
            return 0;
        }
    }

    // Đếm tin chưa đọc do người kia gửi
    public static int getUnreadCount(int conversationId, String readerUsername) {
        String sql = "SELECT COUNT(*) FROM messages "
                + "WHERE conversation_id = ? AND sender_username != ? AND is_read = 0";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setString(2, readerUsername);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            System.err.println("[MessageDAO] Lỗi đếm tin nhắn chưa đọc: " + e.getMessage());
        }
        return 0;
    }
}
