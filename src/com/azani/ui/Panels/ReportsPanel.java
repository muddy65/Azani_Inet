package com.azani.ui.Panels;

import com.azani.dao.InstitutionDAO;
import com.azani.dao.InstitutionDAO.InstitutionDetails;
import com.azani.model.Institution;
import com.azani.model.ServicePackage;
import com.azani.service.PdfExportService;
import com.azani.service.PdfExportService.DetailSection;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Builds the report tables, category-charge chart, institution detail modal, and PDF exports. */
public class ReportsPanel extends JPanel {

    // Shared colors for report panels and charts.
    private final Color bgApp = new Color(248, 250, 252);         // Slate 50
    private final Color cardSurface = Color.WHITE;                // Clean White
    private final Color textDark = new Color(15, 23, 42);         // Slate 900
    private final Color textMuted = new Color(100, 116, 139);     // Slate 500
    private final Color borderLight = new Color(226, 232, 240);   // Slate 200
    private final Color primaryAccent = new Color(14, 165, 233);  // Sky Blue 500
    private final Color successGreen = new Color(16, 185, 129);   // Emerald 500
    private final Color dangerRed = new Color(239, 68, 68);       // Red 500
    private final Color slateDark = new Color(51, 65, 85);        // Slate 700

    private DefaultTableModel defaultersModel, disconnectedModel, infraModel, revenueModel, contactsModel;
    private JTable disconnectedTable, contactsTable;
    private JLabel reportStatusLabel;
    private SwingWorker<ReportData, Void> reportWorker;
    private CategoryChargesChart categoryChargesChart;

    // Stores the constructor inputs in this new ReportsPanel object.
    public ReportsPanel() {
        setLayout(new BorderLayout(0, 20));
        setBackground(bgApp);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // --- 1. HEAD PANEL ---
        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBackground(cardSurface);
        titlePanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));

        JLabel title = new JLabel("Reports & Analytics");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(textDark);
        titlePanel.add(title, BorderLayout.WEST);

        reportStatusLabel = new JLabel(" ");
        reportStatusLabel.setForeground(textMuted);
        reportStatusLabel.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        titlePanel.add(reportStatusLabel, BorderLayout.CENTER);

        JButton refreshBtn = new JButton("Refresh Data");
        refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        refreshBtn.setPreferredSize(new Dimension(140, 40));
        refreshBtn.setBorderPainted(false);
        applyHoverEffect(refreshBtn, primaryAccent, new Color(2, 132, 199));
        refreshBtn.addActionListener(e -> loadReportData());
        titlePanel.add(refreshBtn, BorderLayout.EAST);

        // --- 2. MAIN CONTENT PANEL ---
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(bgApp);

        // --- 3. TAB BUTTONS ---
        JPanel topSec = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 10));
        topSec.setBackground(bgApp);
        topSec.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));

        JButton defaultersBtn = new JButton("Defaulters");
        JButton disconnectedBtn = new JButton("Disconnected");
        JButton infraBtn = new JButton("Infrastructure");
        JButton revenueBtn = new JButton("Category Charges");
        JButton contactsBtn = new JButton("Registered Institutions");

        JButton[] tabs = {defaultersBtn, disconnectedBtn, infraBtn, revenueBtn, contactsBtn};
        for (JButton btn : tabs) {
            styleTabButton(btn);
            topSec.add(btn);
        }
        setActiveTab(tabs, defaultersBtn);

        // --- 4. CARDS PANEL ---
        CardLayout cardLayout = new CardLayout();
        JPanel cardsPanel = new JPanel(cardLayout);
        cardsPanel.setBackground(cardSurface);
        cardsPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(10, 10, 10, 10)
        ));

        // Defaulters tab
        defaultersModel = new DefaultTableModel(new String[]{"ID", "Institution Name", "Category", "Monthly Bill", "Fine Surcharged"}, 0);
        cardsPanel.add(createExportableTableCard(defaultersModel, null, "Defaulters Report",
                "Overdue institutions and surcharged fines", null), "DEFAULTERS");

        // Disconnected tab (includes delete action and PDF export)
        disconnectedModel = new DefaultTableModel(new String[]{"ID", "Institution Name", "Category", "Monthly", "Fine", "Reconnection", "Total Due"}, 0);
        disconnectedTable = new JTable(disconnectedModel);
        styleTable(disconnectedTable);
        disconnectedTable.setRowSelectionAllowed(true);
        disconnectedTable.setSelectionBackground(new Color(241, 245, 249));

        JButton deleteBtn = new JButton("Permanently Delete Selected Client");
        deleteBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        deleteBtn.setPreferredSize(new Dimension(280, 40));
        deleteBtn.setBorderPainted(false);
        applyHoverEffect(deleteBtn, dangerRed, new Color(185, 28, 28));
        deleteBtn.addActionListener(e -> deleteDisconnectedClient());

        cardsPanel.add(createExportableTableCard(disconnectedModel, disconnectedTable, "Disconnected Institutions Report",
                "Disconnected accounts, fines, and reconnection totals", null, deleteBtn), "DISCONNECTED");

        // Infrastructure tab
        infraModel = new DefaultTableModel(new String[]{"ID", "Institution", "Category", "Ready", "PCs", "LAN Nodes", "PC Cost", "LAN Cost", "Legacy Hardware", "Installation", "Total Infrastructure Cost"}, 0);
        cardsPanel.add(createExportableTableCard(infraModel, null, "Infrastructure Report",
                "Site readiness, equipment counts, and installation costs", null), "INFRA");

        // Category Charges tab (grouped bar chart + table + PDF export)
        revenueModel = new DefaultTableModel(new String[]{"Category", "Monthly Charges", "Overdue Fines", "Reconnection Fees", "Total Due"}, 0);
        categoryChargesChart = new CategoryChargesChart();
        JPanel revenuePage = new JPanel(new BorderLayout(0, 8));
        revenuePage.setBackground(cardSurface);
        JSplitPane revenueSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
            categoryChargesChart, createTablePanel(revenueModel, null));
        revenueSplit.setResizeWeight(0.45);
        revenueSplit.setDividerSize(6);
        revenueSplit.setBorder(null);
        revenueSplit.setContinuousLayout(true);
        revenuePage.add(revenueSplit, BorderLayout.CENTER);
        revenuePage.add(createBottomActionBar(null, createExportButton("Category Charges Report",
                "Grouped monthly charges, overdue fines, and reconnection fees", revenueModel)), BorderLayout.SOUTH);
        cardsPanel.add(revenuePage, "REVENUE");

        // Registered Institutions tab (searchable by name; clickable rows open the detail modal dialog)
        contactsModel = new DefaultTableModel(new String[]{"ID", "Institution", "Category", "Contact Person", "Phone", "Email", "Registered", "Bandwidth", "Monthly Cost", "Status"}, 0);
        contactsTable = new JTable(contactsModel);
        styleTable(contactsTable);
        contactsTable.setRowSelectionAllowed(true);
        contactsTable.setSelectionBackground(new Color(241, 245, 249));
        contactsTable.setCursor(new Cursor(Cursor.HAND_CURSOR));

        TableRowSorter<DefaultTableModel> contactsSorter = new TableRowSorter<>(contactsModel);
        contactsTable.setRowSorter(contactsSorter);

        contactsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewRow = contactsTable.rowAtPoint(e.getPoint());
                if (viewRow >= 0) {
                    // Translate view row index because active search filtering/sorting shifts displayed indices.
                    int modelRow = contactsTable.convertRowIndexToModel(viewRow);
                    int institutionId = Integer.parseInt(contactsModel.getValueAt(modelRow, 0).toString());
                    String institutionName = String.valueOf(contactsModel.getValueAt(modelRow, 1));
                    openInstitutionDetailsDialog(institutionId, institutionName);
                }
            }
        });

        JPanel contactsPage = createRegisteredInstitutionsCard(contactsSorter);
        cardsPanel.add(contactsPage, "CONTACTS");

        // --- 5. TAB SWAPPING ---
        defaultersBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "DEFAULTERS"); setActiveTab(tabs, defaultersBtn); });
        disconnectedBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "DISCONNECTED"); setActiveTab(tabs, disconnectedBtn); });
        infraBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "INFRA"); setActiveTab(tabs, infraBtn); });
        revenueBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "REVENUE"); setActiveTab(tabs, revenueBtn); });
        contactsBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "CONTACTS"); setActiveTab(tabs, contactsBtn); });

        mainPanel.add(topSec, BorderLayout.NORTH);
        mainPanel.add(cardsPanel, BorderLayout.CENTER);
        add(titlePanel, BorderLayout.NORTH);
        add(mainPanel, BorderLayout.CENTER);

        loadReportData();
    }

    // --- DETAIL DIALOG FOR CLICKED INSTITUTION ---

    /** Opens a modal dialog above ReportsPanel showing full institution details, payments, and PDF export. */
    private void openInstitutionDetailsDialog(int institutionId, String fallbackName) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, fallbackName + " - Institution Details", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(860, 640);
        dialog.setMinimumSize(new Dimension(720, 520));
        dialog.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(bgApp);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        // Top action bar: Refresh (left), Export PDF (center), Back (right) per wireframe layout.
        JPanel topBar = new JPanel(new GridLayout(1, 3, 20, 0));
        topBar.setBackground(bgApp);

        JButton refreshBtn = createActionButton("Refresh", primaryAccent, new Color(2, 132, 199), 130);
        JButton exportBtn = createActionButton("Export PDF", successGreen, new Color(4, 120, 87), 150);
        JButton backBtn = createActionButton("Back", slateDark, new Color(30, 41, 59), 130);
        exportBtn.setEnabled(false);

        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        leftWrap.setOpaque(false);
        leftWrap.add(refreshBtn);

        JPanel centerWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        centerWrap.setOpaque(false);
        centerWrap.add(exportBtn);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rightWrap.setOpaque(false);
        rightWrap.add(backBtn);

        topBar.add(leftWrap);
        topBar.add(centerWrap);
        topBar.add(rightWrap);

        // Main bordered card holding institution summary details and payments table.
        JPanel contentCard = new JPanel(new BorderLayout(0, 14));
        contentCard.setBackground(cardSurface);
        contentCard.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(18, 20, 18, 20)
        ));

        // Header inside card
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(cardSurface);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, borderLight),
            BorderFactory.createEmptyBorder(0, 0, 10, 0)
        ));

        JLabel titleLbl = new JLabel(fallbackName);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 20));
        titleLbl.setForeground(textDark);

        JLabel statusLbl = new JLabel("Loading details...");
        statusLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statusLbl.setForeground(textMuted);

        headerPanel.add(titleLbl, BorderLayout.WEST);
        headerPanel.add(statusLbl, BorderLayout.EAST);

        // Container populated once background query completes.
        JPanel detailsGrid = new JPanel(new GridLayout(1, 3, 14, 0));
        detailsGrid.setBackground(cardSurface);

        DefaultTableModel paymentsModel = new DefaultTableModel(
                new String[]{"Payment ID", "Payment For", "Amount", "Payment Date", "Billing Period"}, 0);
        JTable paymentsTable = new JTable(paymentsModel);
        styleTable(paymentsTable);

        JPanel tableSection = new JPanel(new BorderLayout(0, 8));
        tableSection.setBackground(cardSurface);
        JLabel tableTitle = new JLabel("Payments Recorded");
        tableTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        tableTitle.setForeground(textDark);

        JScrollPane tableScroll = new JScrollPane(paymentsTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(borderLight, 1));
        tableScroll.getViewport().setBackground(cardSurface);
        tableScroll.setPreferredSize(new Dimension(0, 210));

        JLabel totalPaidLbl = new JLabel("Total Paid: KSh 0.00");
        totalPaidLbl.setFont(new Font("Segoe UI", Font.BOLD, 14));
        totalPaidLbl.setForeground(textDark);
        totalPaidLbl.setHorizontalAlignment(SwingConstants.RIGHT);

        tableSection.add(tableTitle, BorderLayout.NORTH);
        tableSection.add(tableScroll, BorderLayout.CENTER);
        tableSection.add(totalPaidLbl, BorderLayout.SOUTH);

        JPanel upperSection = new JPanel(new BorderLayout(0, 14));
        upperSection.setBackground(cardSurface);
        upperSection.add(headerPanel, BorderLayout.NORTH);
        upperSection.add(detailsGrid, BorderLayout.CENTER);

        contentCard.add(upperSection, BorderLayout.NORTH);
        contentCard.add(tableSection, BorderLayout.CENTER);

        root.add(topBar, BorderLayout.NORTH);
        root.add(contentCard, BorderLayout.CENTER);
        dialog.setContentPane(root);

        // Keep the latest loaded record so Export PDF exports the currently displayed snapshot.
        final InstitutionDetails[] loadedDetails = new InstitutionDetails[1];

        Runnable loadDetails = () -> {
            statusLbl.setText("Loading details...");
            statusLbl.setForeground(textMuted);
            exportBtn.setEnabled(false);
            paymentsModel.setRowCount(0);
            detailsGrid.removeAll();
            detailsGrid.revalidate();
            detailsGrid.repaint();

            new SwingWorker<InstitutionDetails, Void>() {
                @Override
                protected InstitutionDetails doInBackground() {
                    return new InstitutionDAO().getInstitutionDetails(institutionId);
                }

                @Override
                protected void done() {
                    try {
                        InstitutionDetails details = get();
                        if (details == null) {
                            statusLbl.setText("Institution not found");
                            statusLbl.setForeground(dangerRed);
                            return;
                        }
                        loadedDetails[0] = details;
                        dialog.setTitle(details.name + " - Institution Details");
                        titleLbl.setText(details.name);

                        String connStatus = details.hasSubscription ? details.connectionStatus : "NO SUBSCRIPTION";
                        statusLbl.setText("Status: " + connStatus);
                        if ("ACTIVE".equalsIgnoreCase(connStatus)) statusLbl.setForeground(successGreen);
                        else if ("DISCONNECTED".equalsIgnoreCase(connStatus)) statusLbl.setForeground(dangerRed);
                        else statusLbl.setForeground(new Color(245, 158, 11));

                        populateInstitutionDetailsGrid(detailsGrid, details);
                        for (Object[] p : details.payments) {
                            paymentsModel.addRow(new Object[]{
                                p[0],
                                p[1],
                                currency(p[2]),
                                p[3] == null ? "—" : p[3].toString(),
                                p[4] == null ? "—" : p[4].toString()
                            });
                        }
                        totalPaidLbl.setText(String.format("Payments: %d   |   Total Paid: %s",
                                details.payments.size(), currency(details.totalPaid)));
                        exportBtn.setEnabled(true);
                        detailsGrid.revalidate();
                        detailsGrid.repaint();
                    } catch (Exception ex) {
                        statusLbl.setText("Failed to load details: " + ex.getMessage());
                        statusLbl.setForeground(dangerRed);
                    }
                }
            }.execute();
        };

        refreshBtn.addActionListener(e -> loadDetails.run());
        backBtn.addActionListener(e -> dialog.dispose());
        exportBtn.addActionListener(e -> {
            if (loadedDetails[0] != null) {
                exportInstitutionDetailPdf(dialog, loadedDetails[0], paymentsModel);
            }
        });

        loadDetails.run();
        dialog.setVisible(true);
    }

    /** Populates the three summary cards inside the clicked-institution detail dialog. */
    private void populateInstitutionDetailsGrid(JPanel detailsGrid, InstitutionDetails d) {
        detailsGrid.removeAll();

        List<String[]> profileRows = new ArrayList<>();
        profileRows.add(new String[]{"Institution ID", String.valueOf(d.id)});
        profileRows.add(new String[]{"Category", d.category});
        profileRows.add(new String[]{"Contact Person", d.contactName});
        profileRows.add(new String[]{"Phone", d.contactPhone});
        profileRows.add(new String[]{"Email", d.contactEmail});
        profileRows.add(new String[]{"Registered", d.registrationDate == null ? "—" : d.registrationDate.toString()});
        detailsGrid.add(createInfoBox("INSTITUTION & CONTACT", profileRows));

        List<String[]> subRows = new ArrayList<>();
        subRows.add(new String[]{"Status", d.hasSubscription ? d.connectionStatus : "None"});
        subRows.add(new String[]{"Bandwidth", d.hasSubscription ? d.bandwidthMbps + " Mbps" : "—"});
        subRows.add(new String[]{"Monthly Cost", d.hasSubscription ? currency(d.monthlyCost) : "—"});
        subRows.add(new String[]{"Billing Period", d.billingPeriod == null ? "—" : d.billingPeriod.toString()});
        subRows.add(new String[]{"Overdue Fine", d.hasSubscription ? currency(d.fineAmount) : "—"});
        subRows.add(new String[]{"Reconnection Fee", d.hasSubscription ? currency(d.reconnectionFee) : "—"});
        subRows.add(new String[]{"Overdue Since", d.overdueSince == null ? "—" : d.overdueSince.toString()});
        detailsGrid.add(createInfoBox("SUBSCRIPTION & BILLING", subRows));

        List<String[]> infraRows = new ArrayList<>();
        infraRows.add(new String[]{"Site Ready", !d.hasInfrastructure ? "—" : (d.infrastructureReady ? "Yes" : "No")});
        infraRows.add(new String[]{"PCs Required", d.hasInfrastructure ? String.valueOf(d.pcsRequired) : "—"});
        infraRows.add(new String[]{"PC Cost", d.hasInfrastructure ? currency(d.pcCost) : "—"});
        infraRows.add(new String[]{"LAN Nodes", d.hasInfrastructure ? String.valueOf(d.lanNodesRequired) : "—"});
        infraRows.add(new String[]{"LAN Cost", d.hasInfrastructure ? currency(d.lanCost) : "—"});
        infraRows.add(new String[]{"Installation Fee", d.hasInfrastructure ? currency(d.installationFee) : "—"});
        infraRows.add(new String[]{"Legacy Hardware", d.hasInfrastructure ? currency(d.legacyHardwareCost) : "—"});
        detailsGrid.add(createInfoBox("INFRASTRUCTURE", infraRows));
    }

    /** Builds one bordered key-value card for the institution details modal. */
    private JPanel createInfoBox(String heading, List<String[]> rows) {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(bgApp);
        box.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel title = new JLabel(heading);
        title.setFont(new Font("Segoe UI", Font.BOLD, 11));
        title.setForeground(primaryAccent);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(title);
        box.add(Box.createVerticalStrut(6));

        for (String[] pair : rows) {
            JPanel rowPanel = new JPanel(new BorderLayout(8, 0));
            rowPanel.setOpaque(false);
            rowPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
            rowPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));

            JLabel keyLbl = new JLabel(pair[0] + ":");
            keyLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            keyLbl.setForeground(textMuted);

            JLabel valLbl = new JLabel(pair[1]);
            valLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            valLbl.setForeground(textDark);
            valLbl.setHorizontalAlignment(SwingConstants.RIGHT);

            rowPanel.add(keyLbl, BorderLayout.WEST);
            rowPanel.add(valLbl, BorderLayout.CENTER);
            box.add(rowPanel);
            box.add(Box.createVerticalStrut(3));
        }
        return box;
    }

    /** Exports the clicked institution's full details and payments table to PDF with its name as title. */
    private void exportInstitutionDetailPdf(Component parent, InstitutionDetails d, DefaultTableModel paymentsModel) {
        Path outputPath = PdfExportService.choosePdfDestination(parent, d.name);
        if (outputPath == null) return;

        List<DetailSection> sections = new ArrayList<>();
        sections.add(new DetailSection("Institution & Contact Details", List.of(
                new String[]{"Institution ID", String.valueOf(d.id)},
                new String[]{"Category", d.category},
                new String[]{"Contact Person", d.contactName},
                new String[]{"Phone", d.contactPhone},
                new String[]{"Email", d.contactEmail},
                new String[]{"Registered", d.registrationDate == null ? "-" : d.registrationDate.toString()}
        )));
        sections.add(new DetailSection("Subscription & Billing", List.of(
                new String[]{"Status", d.hasSubscription ? d.connectionStatus : "None"},
                new String[]{"Bandwidth", d.hasSubscription ? d.bandwidthMbps + " Mbps" : "-"},
                new String[]{"Monthly Cost", d.hasSubscription ? currency(d.monthlyCost) : "-"},
                new String[]{"Billing Period", d.billingPeriod == null ? "-" : d.billingPeriod.toString()},
                new String[]{"Overdue Fine", d.hasSubscription ? currency(d.fineAmount) : "-"},
                new String[]{"Reconnection Fee", d.hasSubscription ? currency(d.reconnectionFee) : "-"},
                new String[]{"Overdue Since", d.overdueSince == null ? "-" : d.overdueSince.toString()}
        )));
        sections.add(new DetailSection("Infrastructure", List.of(
                new String[]{"Site Ready", !d.hasInfrastructure ? "-" : (d.infrastructureReady ? "Yes" : "No")},
                new String[]{"PCs Required", d.hasInfrastructure ? String.valueOf(d.pcsRequired) : "-"},
                new String[]{"PC Cost", d.hasInfrastructure ? currency(d.pcCost) : "-"},
                new String[]{"LAN Nodes", d.hasInfrastructure ? String.valueOf(d.lanNodesRequired) : "-"},
                new String[]{"LAN Cost", d.hasInfrastructure ? currency(d.lanCost) : "-"},
                new String[]{"Installation Fee", d.hasInfrastructure ? currency(d.installationFee) : "-"},
                new String[]{"Legacy Hardware", d.hasInfrastructure ? currency(d.legacyHardwareCost) : "-"}
        )));

        String[] headers = PdfExportService.extractHeaders(paymentsModel);
        List<String[]> rows = PdfExportService.extractRows(paymentsModel);
        String subtitle = d.category + " | Status: " + (d.hasSubscription ? d.connectionStatus : "No Subscription");
        String footer = String.format("Total Payments: %d   |   Total Paid: %s", d.payments.size(), currency(d.totalPaid));

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                PdfExportService.exportDetailsAndTableReport(
                        outputPath, d.name, subtitle, sections, "Payments Recorded", headers, rows, footer);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(parent, "PDF saved to:\n" + outputPath.toAbsolutePath(),
                            "Export Successful", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(parent, "Could not export PDF: " + ex.getMessage(),
                            "Export Failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    // --- REPORT PANEL EXPORT HELPERS ---

    /** Wraps a report table with a bottom bar containing an Export PDF button and optional extra controls. */
    private JPanel createExportableTableCard(DefaultTableModel model, JTable customTable, String reportTitle,
                                             String reportSubtitle, String helperNote, JButton... extraButtons) {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(cardSurface);
        page.add(createTablePanel(model, customTable), BorderLayout.CENTER);

        JButton exportBtn = createExportButton(reportTitle, reportSubtitle, model);
        JButton[] allButtons = new JButton[extraButtons.length + 1];
        System.arraycopy(extraButtons, 0, allButtons, 0, extraButtons.length);
        allButtons[extraButtons.length] = exportBtn;
        page.add(createBottomActionBar(helperNote, allButtons), BorderLayout.SOUTH);
        return page;
    }

    /** Creates an Export PDF button wired to export the supplied report table model. */
    private JButton createExportButton(String reportTitle, String reportSubtitle, DefaultTableModel model) {
        JButton exportBtn = createActionButton("Export PDF", successGreen, new Color(4, 120, 87), 140);
        exportBtn.addActionListener(e -> exportReportTable(reportTitle, reportSubtitle, model));
        return exportBtn;
    }

    /** Builds the bottom toolbar inside a report tab for helper hints and action buttons. */
    private JPanel createBottomActionBar(String helperNote, JButton... buttons) {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(cardSurface);
        bar.setBorder(BorderFactory.createEmptyBorder(12, 6, 4, 6));

        if (helperNote != null && !helperNote.isBlank()) {
            JLabel noteLbl = new JLabel(helperNote);
            noteLbl.setFont(new Font("Segoe UI", Font.ITALIC, 12));
            noteLbl.setForeground(textMuted);
            bar.add(noteLbl, BorderLayout.WEST);
        }

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        btnGroup.setBackground(cardSurface);
        for (JButton btn : buttons) {
            btnGroup.add(btn);
        }
        bar.add(btnGroup, BorderLayout.EAST);
        return bar;
    }

    /** Builds the Registered Institutions card with a live name-search bar and PDF export. */
    private JPanel createRegisteredInstitutionsCard(TableRowSorter<DefaultTableModel> sorter) {
        JPanel page = new JPanel(new BorderLayout(0, 10));
        page.setBackground(cardSurface);

        // Search toolbar above the table for filtering institutions by name.
        JPanel searchBar = new JPanel(new BorderLayout(10, 0));
        searchBar.setBackground(cardSurface);
        searchBar.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        JLabel searchLabel = new JLabel("Search by Name:");
        searchLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        searchLabel.setForeground(textMuted);

        JTextField searchField = new JTextField();
        searchField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        searchField.setBackground(bgApp);
        searchField.setForeground(textDark);
        searchField.setToolTipText("Type an institution name to filter");
        searchField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(7, 12, 7, 12)
        ));

        JButton clearBtn = createActionButton("Clear", slateDark, new Color(30, 41, 59), 90);
        clearBtn.setPreferredSize(new Dimension(90, 36));
        clearBtn.addActionListener(e -> searchField.setText(""));

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void applyFilter() {
                String query = searchField.getText().trim();
                if (query.isEmpty()) {
                    sorter.setRowFilter(null);
                } else {
                    // Column 1 holds the institution name; Pattern.quote prevents regex characters from breaking search.
                    sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(query), 1));
                }
            }

            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        searchBar.add(searchLabel, BorderLayout.WEST);
        searchBar.add(searchField, BorderLayout.CENTER);
        searchBar.add(clearBtn, BorderLayout.EAST);

        JButton exportBtn = createActionButton("Export PDF", successGreen, new Color(4, 120, 87), 140);
        exportBtn.addActionListener(e -> exportTableView(
                "Registered Institutions Report",
                "Registered institutions, primary contacts, and subscription tiers",
                contactsModel,
                contactsTable));

        page.add(searchBar, BorderLayout.NORTH);
        page.add(createTablePanel(contactsModel, contactsTable), BorderLayout.CENTER);
        page.add(createBottomActionBar(
                "Click any institution row to view full details and payment history.", exportBtn), BorderLayout.SOUTH);
        return page;
    }

    /** Prompts for a file path and writes a report tab's table model to PDF off the EDT. */
    private void exportReportTable(String title, String subtitle, DefaultTableModel model) {
        exportTableView(title, subtitle, model, null);
    }

    /** Writes either the filtered JTable view or the full DefaultTableModel to a PDF file. */
    private void exportTableView(String title, String subtitle, DefaultTableModel model, JTable tableView) {
        int rowCount = (tableView != null) ? tableView.getRowCount() : model.getRowCount();
        if (rowCount == 0) {
            JOptionPane.showMessageDialog(this, "There is no data to export in this report.",
                    "Nothing to Export", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Path outputPath = PdfExportService.choosePdfDestination(this, title);
        if (outputPath == null) return;

        String[] headers = PdfExportService.extractHeaders(model);
        List<String[]> rows;
        if (tableView != null) {
            int cols = model.getColumnCount();
            rows = new ArrayList<>(rowCount);
            for (int r = 0; r < rowCount; r++) {
                int modelRow = tableView.convertRowIndexToModel(r);
                String[] row = new String[cols];
                for (int c = 0; c < cols; c++) {
                    Object val = model.getValueAt(modelRow, c);
                    row[c] = val == null ? "" : String.valueOf(val);
                }
                rows.add(row);
            }
        } else {
            rows = PdfExportService.extractRows(model);
        }
        reportStatusLabel.setText("Exporting " + title + "...");

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                PdfExportService.exportTableReport(outputPath, title, subtitle, headers, rows);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    reportStatusLabel.setText("Exported " + outputPath.getFileName());
                    JOptionPane.showMessageDialog(ReportsPanel.this,
                            "PDF saved to:\n" + outputPath.toAbsolutePath(),
                            "Export Successful", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    reportStatusLabel.setText("Export failed: " + ex.getMessage());
                    JOptionPane.showMessageDialog(ReportsPanel.this,
                            "Could not export PDF: " + ex.getMessage(),
                            "Export Failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    // --- LOGIC & HELPERS ---
    private void deleteDisconnectedClient() {
        int row = disconnectedTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Please select a disconnected client to delete.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String name = disconnectedModel.getValueAt(row, 1).toString();
        int confirm = JOptionPane.showConfirmDialog(this, "Permanently delete " + name + "?", "Confirm Wipe", JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            reportStatusLabel.setText("Deleting " + name + "…");
            new SwingWorker<Boolean, Void>() {
                @Override
                // Runs slow database work away from Swing UI thread.
                protected Boolean doInBackground() {
                    return new InstitutionDAO().deleteInstitution(name);
                }

                @Override
                // Reads the finished background result and updates Swing components on the UI thread.
                protected void done() {
                    try {
                        if (get()) {
                            JOptionPane.showMessageDialog(ReportsPanel.this, name + " has been wiped from the system.");
                            loadReportData();
                        } else {
                            reportStatusLabel.setText("Could not delete " + name);
                        }
                    } catch (Exception ex) {
                        reportStatusLabel.setText("Delete failed: " + ex.getMessage());
                    }
                }
            }.execute();
        }
    }

    // Builds a consistently styled action button with hover color feedback.
    private JButton createActionButton(String text, Color baseColor, Color hoverColor, int width) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btn.setPreferredSize(new Dimension(width, 40));
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        applyHoverEffect(btn, baseColor, hoverColor);
        return btn;
    }

    // Updates tab buttons so the selected report is visually highlighted.
    private void setActiveTab(JButton[] allTabs, JButton active) {
        for (JButton btn : allTabs) {
            btn.setForeground(textMuted);
            btn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }
        active.setForeground(primaryAccent);
        active.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 3, 0, primaryAccent),
            BorderFactory.createEmptyBorder(8, 16, 5, 16)
        ));
    }

    // Wraps a table in a scrollable panel and applies table styling when needed.
    private JPanel createTablePanel(DefaultTableModel model, JTable customTable) {
        JTable table = (customTable == null) ? new JTable(model) : customTable;
        if (customTable == null) styleTable(table);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(cardSurface);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(cardSurface);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // Applies shared font, colors, cursor, and hover behavior to a report tab.
    private void styleTabButton(JButton btn) {
        btn.setFont(new Font("Segoe UI", Font.BOLD, 15));
        btn.setForeground(textMuted);
        btn.setBackground(bgApp);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));

        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            // Changes the component appearance while the pointer is over it.
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                if (btn.getForeground() != primaryAccent) {
                    btn.setForeground(textDark);
                }
            }
            // Restores the component appearance after the pointer leaves it.
            public void mouseExited(java.awt.event.MouseEvent evt) {
                if (btn.getForeground() != primaryAccent) {
                    btn.setForeground(textMuted);
                }
            }
        });
    }

    // Applies the shared visual style to this interface component.
    private void applyHoverEffect(JButton btn, Color defaultColor, Color hoverColor) {
        btn.setBackground(defaultColor);
        btn.setForeground(Color.WHITE);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));

        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            // Changes the component appearance while the pointer is over it.
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                btn.setBackground(hoverColor);
            }
            // Restores the component appearance after the pointer leaves it.
            public void mouseExited(java.awt.event.MouseEvent evt) {
                btn.setBackground(defaultColor);
            }
        });
    }

    // Applies fonts, row heights, borders, cell padding, and selection behavior to a report table.
    private void styleTable(JTable table) {
        table.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        table.setForeground(textDark);
        table.setRowHeight(45);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(borderLight);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setRowSelectionAllowed(false);
        table.setFillsViewportHeight(true);
        table.setDefaultEditor(Object.class, null);

        // Padded Cell Renderer for all columns
        DefaultTableCellRenderer paddedRenderer = new DefaultTableCellRenderer() {
            @Override
            // Creates the visual component Swing uses to display one table cell.
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                ((JComponent) c).setBorder(BorderFactory.createEmptyBorder(0, 15, 0, 15));
                return c;
            }
        };

        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(paddedRenderer);
        }

        JTableHeader header = table.getTableHeader();
        header.setBackground(cardSurface);
        header.setForeground(textMuted);
        header.setFont(new Font("Segoe UI", Font.BOLD, 13));
        header.setPreferredSize(new Dimension(0, 45));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, borderLight));

        // Pad the headers too
        ((DefaultTableCellRenderer) header.getDefaultRenderer()).setHorizontalAlignment(JLabel.LEFT);
    }

    // Loads all report datasets in the background and refreshes the report tables when complete.
    public void loadReportData() {
        // Report queries use the remote database, so keep them off Swing's event thread.
        if (reportWorker != null && !reportWorker.isDone()) return;

        defaultersModel.setRowCount(0);
        disconnectedModel.setRowCount(0);
        infraModel.setRowCount(0);
        revenueModel.setRowCount(0);
        contactsModel.setRowCount(0);

        reportStatusLabel.setText("Loading reports…");
        reportWorker = new SwingWorker<>() {
            @Override
            // Runs slow database work away from Swing UI thread.
            protected ReportData doInBackground() {
                InstitutionDAO dao = new InstitutionDAO();
                return new ReportData(
                    dao.getDefaultersReport(),
                    dao.getDisconnectedReport(),
                    dao.getInfrastructureReport(),
                    dao.getCategoryRevenueReport(),
                    dao.getContactsDirectory()
                );
            }

            @Override
            // Reads the finished background result and updates Swing components on the UI thread.
            protected void done() {
                try {
                    populateReports(get());
                    reportStatusLabel.setText("Reports updated");
                } catch (Exception ex) {
                    reportStatusLabel.setText("Could not load reports: " + ex.getMessage());
                    System.err.println("Error loading reports: " + ex.getMessage());
                }
            }
        };
        reportWorker.execute();
    }

    // Copies query results into report table models and formats values for display.
    private void populateReports(ReportData data) {
        for (Object[] row : data.defaulters) {
            defaultersModel.addRow(new Object[]{row[0], row[1], row[2], "KSh " + row[3], "KSh " + row[4]});
        }
        for (Object[] row : data.disconnected) {
            disconnectedModel.addRow(new Object[]{row[0], row[1], row[2], currency(row[3]), currency(row[4]), currency(row[5]), currency(row[6])});
        }
        for (Object[] row : data.infrastructure) {
            infraModel.addRow(new Object[]{row[0], row[1], row[2], row[3], row[4], row[5], currency(row[6]), currency(row[7]), currency(row[8]), currency(row[9]), currency(row[10])});
        }
        for (Object[] row : data.revenue) {
            revenueModel.addRow(new Object[]{row[0], currency(row[1]), currency(row[2]), currency(row[3]), currency(row[4])});
        }
        categoryChargesChart.setData(data.revenue);
        for (Institution institution : data.contacts) {
            ServicePackage servicePackage = institution.getServicePackage();
            Object bandwidth = servicePackage == null || servicePackage.getBandwidthMbps() == 0
                    ? "Pending" : servicePackage.getBandwidthMbps() + " Mbps";
            Object monthlyCost = servicePackage == null ? "—" : currency(servicePackage.getMonthlyCost());
            Object connectionStatus = servicePackage == null ? "—" : servicePackage.getConnectionStatus();
            contactsModel.addRow(new Object[]{institution.getId(), institution.getName(), institution.getCategory(),
                    institution.getContactName(), institution.getContactPhone(), institution.getContactEmail(),
                    institution.getRegistrationDate(), bandwidth, monthlyCost, connectionStatus});
        }
    }

    private static final class ReportData {
        final List<Object[]> defaulters;
        final List<Object[]> disconnected;
        final List<Object[]> infrastructure;
        final List<Object[]> revenue;
        final List<Institution> contacts;

        ReportData(List<Object[]> defaulters, List<Object[]> disconnected,
                   List<Object[]> infrastructure, List<Object[]> revenue,
                   List<Institution> contacts) {
            this.defaulters = defaulters;
            this.disconnected = disconnected;
            this.infrastructure = infrastructure;
            this.revenue = revenue;
            this.contacts = contacts;
        }
    }

    /** Swing-only grouped bar chart for category monthly charges, fines, and reconnection fees. */
    private final class CategoryChargesChart extends JPanel {
        private final Color[] seriesColors = {
            primaryAccent, new Color(245, 158, 11), new Color(139, 92, 246)
        };
        private final String[] seriesNames = {"Monthly", "Overdue fines", "Reconnection"};
        private List<Object[]> rows = List.of();

        CategoryChargesChart() {
            setBackground(cardSurface);
            setPreferredSize(new Dimension(500, 230));
            setMinimumSize(new Dimension(300, 150));
        }

        void setData(List<Object[]> rows) {
            this.rows = rows;
            repaint();
        }

        @Override
        // Draws the chart or other custom content whenever Swing repaints this panel.
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 11));

            int legendX = 16;
            for (int i = 0; i < seriesNames.length; i++) {
                g.setColor(seriesColors[i]);
                g.fillRoundRect(legendX, 10, 12, 12, 3, 3);
                g.setColor(textMuted);
                g.drawString(seriesNames[i], legendX + 17, 20);
                legendX += 105;
            }

            if (rows.isEmpty()) {
                g.setColor(textMuted);
                g.drawString("No category charge data available", 16, 52);
                g.dispose();
                return;
            }

            int left = 58, right = 16, top = 38, bottom = 32;
            int width = getWidth() - left - right;
            int height = getHeight() - top - bottom;
            if (width <= 0 || height <= 0) { g.dispose(); return; }

            double max = 0;
            for (Object[] row : rows) {
                for (int i = 1; i <= 3; i++) {
                    max = Math.max(max, ((Number) row[i]).doubleValue());
                }
            }
            if (max <= 0) max = 1;

            for (int tick = 0; tick <= 4; tick++) {
                int y = top + height - tick * height / 4;
                g.setColor(borderLight);
                g.drawLine(left, y, left + width, y);
                g.setColor(textMuted);
                g.drawString(compactAmount(max * tick / 4), 4, y + 4);
            }

            int slot = width / rows.size();
            int groupWidth = Math.min(72, Math.max(18, slot - 12));
            int barWidth = Math.max(3, groupWidth / 3 - 2);
            for (int category = 0; category < rows.size(); category++) {
                Object[] row = rows.get(category);
                int groupX = left + category * slot + (slot - groupWidth) / 2;
                for (int series = 0; series < 3; series++) {
                    double value = ((Number) row[series + 1]).doubleValue();
                    int barHeight = (int) Math.round(height * value / max);
                    int x = groupX + series * (barWidth + 2);
                    int y = top + height - barHeight;
                    g.setColor(seriesColors[series]);
                    g.fillRoundRect(x, y, barWidth, barHeight, 4, 4);
                }
                g.setColor(textMuted);
                String label = String.valueOf(row[0]);
                if (label.length() > 12) label = label.substring(0, 11) + "…";
                FontMetrics metrics = g.getFontMetrics();
                g.drawString(label, left + category * slot + (slot - metrics.stringWidth(label)) / 2,
                    top + height + 19);
            }
            g.dispose();
        }

        // Shortens large numeric chart labels so they fit in the available space.
        private String compactAmount(double amount) {
            if (amount >= 1_000_000) return String.format("%.1fM", amount / 1_000_000);
            if (amount >= 1_000) return String.format("%.0fK", amount / 1_000);
            return String.format("%.0f", amount);
        }
    }

    // Formats a number as Kenyan shillings with commas and two decimal places.
    private String currency(Object value) {
        if (value == null) return "KSh 0.00";
        return String.format("KSh %,.2f", ((Number) value).doubleValue());
    }
}
