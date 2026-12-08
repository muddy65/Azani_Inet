package com.azani.ui;

import com.azani.ui.Panels.HomePanel;
import com.azani.ui.Panels.RegisterPanel;
import com.azani.ui.Panels.BillingPanel;
import com.azani.ui.Panels.ReportsPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Creates the main window and connects the application screens. */
public class MainDashboard extends JFrame {

    // Shared colors used by the sidebar and its selected state.
    private final Color navyBlue = new Color(26, 32, 44);
    private final Color navyHover = new Color(39, 48, 67); // Lighter color for hover effect
    private final Color textGray = new Color(148, 163, 184);
    private final Color teal = new Color(32, 201, 151);

    // Track which button is currently active
    private JButton activeButton;

    // Stores the constructor inputs in this new MainDashboard object.
    public MainDashboard() {
        // Configure the application window before building its panels.
        setSize(1200, 750); // Optimized for modern screens
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setTitle("AZANI ISP - Management System");
        ImageIcon rawWifi = new ImageIcon(getClass().getResource("/com/azani/ui/icons/wifi.png"));
        Image scaledWifi = rawWifi.getImage().getScaledInstance(28, 28, Image.SCALE_SMOOTH);
        setIconImage(scaledWifi);

        JPanel mainPanel = new JPanel(new BorderLayout());

        // CardLayout keeps each screen in the same content area.
        CardLayout cardLayout = new CardLayout();
        JPanel contentPanel = new JPanel(cardLayout);

        HomePanel homePage = new HomePanel();
        RegisterPanel registrationPage = new RegisterPanel();
        BillingPanel paymentsPage = new BillingPanel();
        ReportsPanel reportsPage = new ReportsPanel();
        registrationPage.setOnDataChanged(homePage::loadRealData);
        paymentsPage.setOnDataChanged(homePage::loadRealData);

        contentPanel.add(homePage, "HOME");
        contentPanel.add(registrationPage, "REGISTER");
        contentPanel.add(paymentsPage, "PAYMENTS");
        contentPanel.add(reportsPage, "REPORTS");

        // The sidebar stays fixed while the selected screen fills the remaining space.
        JPanel sidebarPanel = new JPanel(new BorderLayout());
        sidebarPanel.setBackground(navyBlue);
        sidebarPanel.setPreferredSize(new Dimension(260, 0)); // Fixed width for sidebar

        // Sidebar branding.
        JPanel logoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 25));
        logoPanel.setBackground(navyBlue);

        try {
            JLabel wifiIcon = new JLabel(new ImageIcon(scaledWifi));
            logoPanel.add(wifiIcon);
        } catch (Exception e) {
            System.out.println("Icon missing: wifi.png");
        }
        
        JLabel lblAzani = new JLabel("AZANI");
        lblAzani.setForeground(Color.WHITE);
        lblAzani.setFont(new Font("Segoe UI", Font.BOLD, 24));
        
        JLabel lblIsp = new JLabel("ISP");
        lblIsp.setForeground(teal);
        lblIsp.setFont(new Font("Segoe UI", Font.BOLD, 24));
        
        logoPanel.add(lblAzani);
        logoPanel.add(lblIsp);
        sidebarPanel.add(logoPanel, BorderLayout.NORTH);

        // Navigation buttons share one style and one card name per screen.
        JPanel menuPanel = new JPanel();
        menuPanel.setLayout(new BoxLayout(menuPanel, BoxLayout.Y_AXIS));
        menuPanel.setBackground(navyBlue);
        menuPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0)); 

        JLabel textMenu = new JLabel("MAIN MENU");
        textMenu.setForeground(textGray);
        textMenu.setFont(new Font("Segoe UI", Font.BOLD, 12));
        textMenu.setBorder(BorderFactory.createEmptyBorder(0, 25, 15, 0));
        textMenu.setAlignmentX(Component.LEFT_ALIGNMENT);
        menuPanel.add(textMenu);
        
        JButton dashboardBtn = createSidebarButton("Dashboard", "/com/azani/ui/icons/dashboard.png");
        JButton registrationBtn = createSidebarButton("Registration", "/com/azani/ui/icons/registration.png");
        JButton paymentsBtn = createSidebarButton("Payments & Billing", "/com/azani/ui/icons/billing.png");
        JButton reportsBtn = createSidebarButton("Reports", "/com/azani/ui/icons/reports.png");

        JButton[] allButtons = {dashboardBtn, registrationBtn, paymentsBtn, reportsBtn};

        // Keep the selected button style in sync with the visible card.
        addMenuLogic(dashboardBtn, "HOME", cardLayout, contentPanel, allButtons);
        addMenuLogic(registrationBtn, "REGISTER", cardLayout, contentPanel, allButtons);
        addMenuLogic(paymentsBtn, "PAYMENTS", cardLayout, contentPanel, allButtons);
        addMenuLogic(reportsBtn, "REPORTS", cardLayout, contentPanel, allButtons);
        reportsBtn.addActionListener(e -> reportsPage.loadReportData());
        
        // Dashboard is the first card shown at startup.
        activeButton = dashboardBtn;
        dashboardBtn.setBackground(teal);
        dashboardBtn.setFont(new Font("Segoe UI", Font.BOLD, 15));

        menuPanel.add(dashboardBtn);
        menuPanel.add(Box.createVerticalStrut(5));
        menuPanel.add(registrationBtn);
        menuPanel.add(Box.createVerticalStrut(5));
        menuPanel.add(paymentsBtn);
        menuPanel.add(Box.createVerticalStrut(5));
        menuPanel.add(reportsBtn);

        sidebarPanel.add(menuPanel, BorderLayout.CENTER);

        // Admin identity footer.
        JPanel adminPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 20));
        adminPanel.setBackground(navyBlue);
        adminPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(39, 48, 67))); // Subtle separator line

        JLabel avatar = new JLabel("   A   ");
        avatar.setOpaque(true);
        avatar.setBackground(teal);
        avatar.setForeground(Color.WHITE);
        avatar.setFont(new Font("Segoe UI", Font.BOLD, 18));
        
        JPanel adminTextPanel = new JPanel(new GridLayout(2, 1));
        adminTextPanel.setBackground(navyBlue);
        JLabel adminName = new JLabel("Admin User");
        adminName.setForeground(Color.WHITE);
        adminName.setFont(new Font("Segoe UI", Font.BOLD, 14));
        JLabel adminRole = new JLabel("System Manager");
        adminRole.setForeground(textGray);
        adminRole.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        
        adminTextPanel.add(adminName);
        adminTextPanel.add(adminRole);
        
        adminPanel.add(avatar);
        adminPanel.add(adminTextPanel);
        
        sidebarPanel.add(adminPanel, BorderLayout.SOUTH);
        
        // Assemble the sidebar and screen area in the main window.
        mainPanel.add(sidebarPanel, BorderLayout.WEST);
        mainPanel.add(contentPanel, BorderLayout.CENTER);

        add(mainPanel);
    }
    
    /**
     * Creates a sidebar button and loads its icon from the classpath.
     */
    private JButton createSidebarButton(String text, String iconPath) {
        JButton btn = new JButton(text);
        btn.setForeground(Color.WHITE);
        btn.setBackground(navyBlue);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setOpaque(true);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45)); // Uniform height
        btn.setBorder(BorderFactory.createEmptyBorder(10, 25, 10, 25)); // Inner padding

        try {
            ImageIcon icon = new ImageIcon(getClass().getResource(iconPath));
            btn.setIcon(icon);
            btn.setIconTextGap(15);
        } catch (Exception e) {
            System.out.println("Icon missing: " + iconPath);
        }

        // Hovering must not override the selected button color.
        btn.addMouseListener(new MouseAdapter() {
            @Override
            // Changes the component appearance while the pointer is over it.
            public void mouseEntered(MouseEvent e) {
                if (btn != activeButton) {
                    btn.setBackground(navyHover);
                }
            }
            @Override
            // Restores the component appearance after the pointer leaves it.
            public void mouseExited(MouseEvent e) {
                if (btn != activeButton) {
                    btn.setBackground(navyBlue);
                }
            }
        });

        return btn;
    }

    /**
     * Shows the requested screen and updates the selected button styling.
     */
    private void addMenuLogic(JButton btn, String cardName, CardLayout layout, JPanel container, JButton[] allBtns) {
        btn.addActionListener(e -> {
            layout.show(container, cardName);
            activeButton = btn;
            
            for (JButton b : allBtns) {
                b.setBackground(navyBlue);
                b.setFont(new Font("Segoe UI", Font.PLAIN, 15));
            }
            
            btn.setBackground(teal);
            btn.setFont(new Font("Segoe UI", Font.BOLD, 15));
        });
    }

    // Starts the Swing application by creating and displaying the main window on the UI thread.
    public static void main(String[] args) {
        try {
            javax.swing.UIManager.put("defaultFont", new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 14));
            
            javax.swing.UIManager.setLookAndFeel("com.formdev.flatlaf.FlatLightLaf");

            javax.swing.UIManager.put("Button.arc", 8);
            javax.swing.UIManager.put("Component.arc", 8);
            javax.swing.UIManager.put("TextComponent.arc", 8);

            System.setProperty("flatlaf.useNativeLibrary", "true");

        } catch(Exception e) {
            System.out.println(e);
        }
        
        SwingUtilities.invokeLater(() -> {
            new MainDashboard().setVisible(true);
        });
    }
}
