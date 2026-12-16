
package com.example.qrticket.service;

import com.example.qrticket.dto.checkin.CheckInRequest;
import com.example.qrticket.dto.checkin.CheckInResponse;
import com.example.qrticket.entity.CheckIn;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketStatus;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.CheckInRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;

import java.time.LocalDateTime;

@Service
public class CheckInService {

        private final TicketRepository ticketRepository;
        private final CheckInRepository checkInRepository;
        private final UserRepository userRepository;

        public CheckInService(
                        TicketRepository ticketRepository,
                        CheckInRepository checkInRepository,
                        UserRepository userRepository) {
                this.ticketRepository = ticketRepository;
                this.checkInRepository = checkInRepository;
                this.userRepository = userRepository;
        }

        @Transactional
        public CheckInResponse checkIn(
                        String email,
                        CheckInRequest request) {
                // 1. Kiểm tra request
                if (request == null
                                || request.getQrToken() == null
                                || request.getQrToken().isBlank()) {
                        throw new IllegalArgumentException("QR token is required");
                }

                // 2. Lấy Organizer đang đăng nhập
                User organizer = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException("Organizer account not found"));

                if (organizer.getRole() != Role.ORGANIZER) {
                        throw new AccessDeniedException(
                                        "Only organizers can check in tickets");
                }

                if (!organizer.isActive()) {
                        throw new AccessDeniedException(
                                        "Your account is inactive");
                }

                // 3. Tìm và khóa vé trong transaction
                Ticket ticket = ticketRepository.findByQrTokenForUpdate(
                                request.getQrToken().trim())
                                .orElseThrow(() -> new IllegalArgumentException("Invalid QR code"));

                // 4. Kiểm tra trạng thái vé
                if (ticket.getStatus() == TicketStatus.USED) {
                        throw new IllegalStateException(
                                        "This ticket has already been used");
                }

                if (ticket.getStatus() == TicketStatus.CANCELLED) {
                        throw new IllegalStateException(
                                        "This ticket has been cancelled");
                }

                if (ticket.getStatus() != TicketStatus.VALID) {
                        throw new IllegalStateException(
                                        "This ticket is not valid for check-in");
                }

                // 5. Kiểm tra Organizer có sở hữu sự kiện không
                Long eventOrganizerId = ticket.getBookingItem()
                                .getTicketType()
                                .getEvent()
                                .getOrganizer()
                                .getId();

                if (!eventOrganizerId.equals(organizer.getId())) {
                        throw new AccessDeniedException(
                                        "You do not have permission to check in this ticket");
                }
                // 6. Kiểm tra trạng thái và thời gian check-in của sự kiện
                Event event = ticket.getBookingItem()
                                .getTicketType()
                                .getEvent();

                LocalDateTime now = LocalDateTime.now();

                // Chỉ cho phép check-in sự kiện đã được xuất bản
                if (event.getStatus() != EventStatus.PUBLISHED) {
                        throw new IllegalStateException(
                                        "Check-in is only available for published events");
                }

                // Cho phép check-in từ 4 tiếng trước giờ bắt đầu
                LocalDateTime checkInStartTime = event.getStartTime().minusHours(4);

                if (now.isBefore(checkInStartTime)) {
                        throw new IllegalStateException(
                                        "Check-in has not opened yet. Check-in starts at: "
                                                        + checkInStartTime);
                }

                // Không cho phép check-in sau khi sự kiện kết thúc
                if (now.isAfter(event.getEndTime())) {
                        throw new IllegalStateException(
                                        "Check-in period has ended. Event ended at: "
                                                        + event.getEndTime());
                }

                // 7. Cập nhật trạng thái vé
                ticket.setStatus(TicketStatus.USED);
                ticketRepository.save(ticket);

                // 8. Ghi nhận lịch sử check-in
                CheckIn checkIn = new CheckIn();
                checkIn.setTicket(ticket);
                checkIn.setCheckedInBy(organizer);
                checkIn.setCheckedInAt(LocalDateTime.now());

                checkIn = checkInRepository.save(checkIn);

                // 9. Trả kết quả
                return CheckInResponse.fromEntity(
                                checkIn,
                                ticket,
                                "Check-in successful");
        }
}
