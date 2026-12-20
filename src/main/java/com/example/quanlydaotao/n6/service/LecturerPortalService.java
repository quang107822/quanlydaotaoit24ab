package com.example.quanlydaotao.n6.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ExportFile;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionStudentsResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.StudentItem;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Dữ liệu cho cổng giảng viên. Mọi hàm nhận lecturerId (= employees.id) từ SESSION,
 * không bao giờ từ client. Lớp không thuộc giảng viên thì trả 404.
 */
@Service
public class LecturerPortalService {

    private static final int REGISTRATION_ACTIVE = 1;

    @PersistenceContext
    private EntityManager em;

    private final EcourseSectionRepository sectionRepository;
    private final CourseRegistrationRepository registrationRepository;

    public LecturerPortalService(
            EcourseSectionRepository sectionRepository,
            CourseRegistrationRepository registrationRepository) {
        this.sectionRepository = sectionRepository;
        this.registrationRepository = registrationRepository;
    }

    @Transactional(readOnly = true)
    public List<SectionItem> listSections(UUID lecturerId, UUID semesterId) {
        String jpql = "select s from EcourseSection s where s.lecturerId = :lid and s.deletedAt is null"
                + (semesterId != null ? " and s.semesterId = :sem" : "")
                + " order by s.code";
        var query = em.createQuery(jpql, EcourseSection.class).setParameter("lid", lecturerId);
        if (semesterId != null) {
            query.setParameter("sem", semesterId);
        }
        List<EcourseSection> sections = query.getResultList();
        if (sections.isEmpty()) {
            return List.of();
        }

        Set<UUID> sectionIds = sections.stream().map(EcourseSection::getId).collect(Collectors.toSet());
        Set<UUID> semesterIds = sections.stream().map(EcourseSection::getSemesterId).collect(Collectors.toSet());

        Map<UUID, String> semesterNames = new HashMap<>();
        em.createQuery("select m from SemesterLookup m where m.id in :ids", SemesterLookup.class)
                .setParameter("ids", semesterIds)
                .getResultList()
                .forEach(m -> semesterNames.put(m.getId(), m.getName()));

        // GIẢ ĐỊNH: schedules.course_section_id = ecourse_sections.id (xem ghi chú cuối bài)
        Map<UUID, List<ScheduleItem>> schedules = new HashMap<>();
        em.createQuery("""
                select c from SectionSchedule c
                where c.courseSectionId in :ids and c.deletedAt is null
                order by c.dayOfWeek, c.startPeriod
                """, SectionSchedule.class)
                .setParameter("ids", sectionIds)
                .getResultList()
                .forEach(c -> schedules
                        .computeIfAbsent(c.getCourseSectionId(), k -> new ArrayList<>())
                        .add(toScheduleItem(c)));

        return sections.stream()
                .map(s -> new SectionItem(
                        s.getId(),
                        s.getCode(),
                        s.getCourseCode(),
                        s.getCourseName(),
                        s.getCredits(),
                        s.getSemesterId(),
                        semesterNames.get(s.getSemesterId()),
                        s.getCurrentEnrolled(),
                        s.getMaxCapacity(),
                        s.getStatus(),
                        schedules.getOrDefault(s.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SectionStudentsResponse listStudents(UUID lecturerId, UUID sectionId) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);

        List<CourseRegistration> registrations = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE);
        if (registrations.isEmpty()) {
            return new SectionStudentsResponse(section.getId(), section.getCode(), section.getCourseName(), List.of());
        }

        Set<UUID> studentIds = registrations.stream()
                .map(CourseRegistration::getStudentId)
                .collect(Collectors.toSet());

        List<StudentItem> students = em
                .createQuery("select st from StudentLookup st where st.id in :ids", StudentLookup.class)
                .setParameter("ids", studentIds)
                .getResultList()
                .stream()
                .map(st -> new StudentItem(st.getId(), st.getCode(), st.getFullName()))
                .sorted(Comparator.comparing(StudentItem::code, Comparator.nullsLast(String::compareTo)))
                .toList();

        return new SectionStudentsResponse(section.getId(), section.getCode(), section.getCourseName(), students);
    }

    @Transactional(readOnly = true)
    public ExportFile exportStudents(UUID lecturerId, UUID sectionId) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);
        SectionStudentsResponse data = listStudents(lecturerId, sectionId);

        SemesterLookup sem = em.find(SemesterLookup.class, section.getSemesterId());
        EmployeeLookup emp = em.find(EmployeeLookup.class, lecturerId);
        String semesterName = sem != null && sem.getName() != null ? sem.getName() : "";
        String lecturerName = emp != null && emp.getFullName() != null ? emp.getFullName() : "";
        String exportDate = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        Map<UUID, String> emailsByStudentId = new HashMap<>();
        Set<UUID> studentIds = data.students().stream().map(StudentItem::id).collect(Collectors.toSet());
        if (!studentIds.isEmpty()) {
            em.createQuery("select st from StudentLookup st where st.id in :ids", StudentLookup.class)
                    .setParameter("ids", studentIds)
                    .getResultList()
                    .forEach(st -> emailsByStudentId.put(st.getId(), st.getEmail() == null ? "" : st.getEmail()));
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.createSheet("Sinh viên");
            final int lastCol = 4;

            Font titleFont = workbook.createFont();
            titleFont.setFontName("Calibri");
            titleFont.setFontHeightInPoints((short) 16);
            titleFont.setBold(true);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            Font baseFont = workbook.createFont();
            baseFont.setFontName("Calibri");
            baseFont.setFontHeightInPoints((short) 11);

            Font boldFont = workbook.createFont();
            boldFont.setFontName("Calibri");
            boldFont.setFontHeightInPoints((short) 11);
            boldFont.setBold(true);

            CellStyle metaStyle = workbook.createCellStyle();
            metaStyle.setFont(baseFont);
            metaStyle.setAlignment(HorizontalAlignment.LEFT);
            metaStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            Font headerFont = workbook.createFont();
            headerFont.setFontName("Calibri");
            headerFont.setFontHeightInPoints((short) 11);
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 0x1E, (byte) 0x40, (byte) 0xAF}, null));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(headerStyle);

            XSSFColor zebraColor = new XSSFColor(new byte[]{(byte) 0xF8, (byte) 0xFA, (byte) 0xFC}, null);
            CellStyle dataCenterStyle = createDataStyle(workbook, baseFont, HorizontalAlignment.CENTER, null);
            CellStyle dataLeftStyle = createDataStyle(workbook, baseFont, HorizontalAlignment.LEFT, null);
            CellStyle zebraCenterStyle = createDataStyle(workbook, baseFont, HorizontalAlignment.CENTER, zebraColor);
            CellStyle zebraLeftStyle = createDataStyle(workbook, baseFont, HorizontalAlignment.LEFT, zebraColor);

            Row r0 = sheet.createRow(0);
            r0.setHeightInPoints(28);
            Cell c0 = r0.createCell(0);
            c0.setCellValue("DANH SÁCH SINH VIÊN LỚP HỌC PHẦN");
            c0.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, lastCol));

            createMetaRow(sheet, 1, lastCol, "Lớp học phần: " + data.sectionCode() + " - " + data.courseName(), metaStyle);
            createMetaRow(sheet, 2, lastCol, "Học kỳ: " + semesterName + " | Giảng viên: " + lecturerName
                    + " | Sĩ số: " + data.students().size(), metaStyle);
            createMetaRow(sheet, 3, lastCol, "Ngày xuất: " + exportDate, metaStyle);

            Row header = sheet.createRow(5);
            header.setHeightInPoints(25);
            String[] headers = {"STT", "Mã sinh viên", "Họ và tên", "Email", "Ghi chú / Điểm danh"};
            for (int col = 0; col < headers.length; col++) {
                Cell hc = header.createCell(col);
                hc.setCellValue(headers[col]);
                hc.setCellStyle(headerStyle);
            }

            int rowIndex = 6;
            int stt = 1;
            for (StudentItem st : data.students()) {
                boolean zebra = (stt % 2 == 0);
                CellStyle cStyle = zebra ? zebraCenterStyle : dataCenterStyle;
                CellStyle lStyle = zebra ? zebraLeftStyle : dataLeftStyle;

                Row row = sheet.createRow(rowIndex++);
                row.setHeightInPoints(23);

                Cell cStt = row.createCell(0);
                cStt.setCellValue(stt++);
                cStt.setCellStyle(cStyle);

                Cell cCode = row.createCell(1);
                cCode.setCellValue(st.code() == null ? "" : st.code());
                cCode.setCellStyle(cStyle);

                Cell cName = row.createCell(2);
                cName.setCellValue(st.fullName() == null ? "" : st.fullName());
                cName.setCellStyle(lStyle);

                Cell cEmail = row.createCell(3);
                cEmail.setCellValue(emailsByStudentId.getOrDefault(st.id(), ""));
                cEmail.setCellStyle(lStyle);

                Cell cNote = row.createCell(4);
                cNote.setCellValue("");
                cNote.setCellStyle(lStyle);
            }

            rowIndex++;
            CellStyle totalStyle = workbook.createCellStyle();
            totalStyle.setFont(boldFont);
            totalStyle.setAlignment(HorizontalAlignment.LEFT);
            Row totalRow = sheet.createRow(rowIndex++);
            totalRow.setHeightInPoints(22);
            Cell totalCell = totalRow.createCell(0);
            totalCell.setCellValue("Tổng số sinh viên: " + data.students().size());
            totalCell.setCellStyle(totalStyle);
            sheet.addMergedRegion(new CellRangeAddress(totalRow.getRowNum(), totalRow.getRowNum(), 0, lastCol));

            rowIndex++;
            CellStyle sigHeaderStyle = workbook.createCellStyle();
            sigHeaderStyle.setFont(boldFont);
            sigHeaderStyle.setAlignment(HorizontalAlignment.CENTER);
            Row sigRow = sheet.createRow(rowIndex++);
            sigRow.setHeightInPoints(20);
            Cell sigCell = sigRow.createCell(3);
            sigCell.setCellValue("Giảng viên phụ trách");
            sigCell.setCellStyle(sigHeaderStyle);
            sheet.addMergedRegion(new CellRangeAddress(sigRow.getRowNum(), sigRow.getRowNum(), 3, lastCol));

            rowIndex += 2;
            CellStyle sigNameStyle = workbook.createCellStyle();
            sigNameStyle.setFont(baseFont);
            sigNameStyle.setAlignment(HorizontalAlignment.CENTER);
            Row sigNameRow = sheet.createRow(rowIndex);
            sigNameRow.setHeightInPoints(20);
            Cell sigNameCell = sigNameRow.createCell(3);
            sigNameCell.setCellValue(lecturerName);
            sigNameCell.setCellStyle(sigNameStyle);
            sheet.addMergedRegion(new CellRangeAddress(sigNameRow.getRowNum(), sigNameRow.getRowNum(), 3, lastCol));

            sheet.setColumnWidth(0, 6 * 256);
            sheet.setColumnWidth(1, 16 * 256);
            sheet.setColumnWidth(2, 32 * 256);
            sheet.setColumnWidth(3, 28 * 256);
            sheet.setColumnWidth(4, 24 * 256);
            sheet.createFreezePane(0, 6);

            sheet.setFitToPage(true);
            PrintSetup ps = sheet.getPrintSetup();
            ps.setLandscape(true);
            ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
            ps.setFitWidth((short) 1);
            ps.setFitHeight((short) 0);

            workbook.write(out);
            return new ExportFile("danh-sach-" + data.sectionCode() + ".xlsx", out.toByteArray());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xuất file Excel.");
        }
    }

    private static XSSFCellStyle createDataStyle(
            XSSFWorkbook workbook, Font font, HorizontalAlignment align, XSSFColor fill) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setAlignment(align);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        if (fill != null) {
            style.setFillForegroundColor(fill);
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        applyThinBorders(style);
        return style;
    }

    private static void createMetaRow(XSSFSheet sheet, int rowIdx, int lastCol, String text, CellStyle style) {
        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(20);
        Cell cell = row.createCell(0);
        cell.setCellValue(text);
        cell.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 0, lastCol));
    }

    private static void applyThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    /** Lớp phải tồn tại và thuộc đúng giảng viên, nếu không trả 404 (không tiết lộ lớp có tồn tại). */
    private EcourseSection requireOwnedSection(UUID lecturerId, UUID sectionId) {
        return sectionRepository.findByIdAndDeletedAtIsNull(sectionId)
                .filter(s -> lecturerId.equals(s.getLecturerId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));
    }

    private ScheduleItem toScheduleItem(SectionSchedule c) {
        // GIẢ ĐỊNH cách đánh số thứ: 2..7 = Thứ 2..Thứ 7, 8 = Chủ nhật (cần đối chiếu dữ liệu thật)
        Integer d = c.getDayOfWeek();
        String day = d == null ? "" : (d >= 2 && d <= 7 ? "Thứ " + d : d == 8 ? "Chủ nhật" : "Ngày " + d);
        String text = day + ", tiết " + c.getStartPeriod() + "-" + c.getEndPeriod();
        return new ScheduleItem(c.getDayOfWeek(), c.getStartPeriod(), c.getEndPeriod(), text);
    }
}