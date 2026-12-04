package private_chat.dao;

import database.DatabaseManager;
import private_chat.model.Conversation;
import private_chat.model.Message;
import util.MessageSearchUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MessageDAO {

    // Lưu tin và cập nhật updated_at của hội thoại
    public static Message saveMessage(int conversationId, String senderUsername, String content) {
        String insertSQL = "INSERT INTO messages(conversation_id, sender_username, content, sent_at) "
                + "VALUES(?, ?, ?, datetime('now', 'localtime'))";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(insertSQL, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, conversationId);
            pstmt.setString(2, senderUsername);
            pstmt.setString(3, content);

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
        String sql = "SELECT id, conversation_id, sender_username, content, sent_at, is_read, is_recalled, is_edited "
                + "FROM messages WHERE id = ?";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new Message(
                            rs.getInt("id"),
                            rs.getInt("conversation_id"),
                            rs.getString("sender_username"),
                            rs.getString("content"),
                            rs.getString("sent_at"),
                            rs.getInt("is_read") == 1,
                            rs.getInt("is_recalled") == 1,
                            rs.getInt("is_edited") == 1);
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
                + "  SELECT id, conversation_id, sender_username, content, sent_at, is_read, is_recalled, is_edited "
                + "  FROM messages "
                + "  WHERE conversation_id = ? AND id < ? "
                + "  ORDER BY id DESC "
                + "  LIMIT ?"
                + ") sub ORDER BY id ASC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setInt(2, upperId);
            pstmt.setInt(3, limit);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new Message(
                            rs.getInt("id"),
                            rs.getInt("conversation_id"),
                            rs.getString("sender_username"),
                            rs.getString("content"),
                            rs.getString("sent_at"),
                            rs.getInt("is_read") == 1,
                            rs.getInt("is_recalled") == 1,
                            rs.getInt("is_edited") == 1));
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
        String sql = "SELECT id, conversation_id, sender_username, content, sent_at, is_read, is_recalled, is_edited "
                + "FROM messages "
                + "WHERE conversation_id = ? AND id < ? AND is_recalled = 0 "
                + "ORDER BY id DESC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, conversationId);
            pstmt.setInt(2, upperId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String content = rs.getString("content");
                    if (MessageSearchUtil.matches(content, normalized)) {
                        list.add(new Message(
                                rs.getInt("id"),
                                rs.getInt("conversation_id"),
                                rs.getString("sender_username"),
                                content,
                                rs.getString("sent_at"),
                                rs.getInt("is_read") == 1,
                                false,
                                rs.getInt("is_edited") == 1));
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
