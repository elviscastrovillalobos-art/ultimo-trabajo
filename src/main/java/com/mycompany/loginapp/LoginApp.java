package com.mycompany.loginapp;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DEMO en memoria: usuarios (con contraseña encriptada) y galerías residirán sólo
 * durante la ejecución.  No hay archivos ni base de datos.
 *
 * - Un usuario "admin" se crea por defecto con contraseña "admin" (SHA‑256).
 * - Panel "Usuarios" sólo visible si el usuario autenticado es admin.
 * - Cada usuario puede subir ≤5 imágenes y añadirles una descripción.
 */
public class LoginApp {

    public static void main(String[] args) {
        // Carga mínima: inyecta admin
        InMemoryStore.init();
        EventQueue.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}

/***********************  ALMACÉN EN MEMORIA  **********************/
class InMemoryStore {
    static final List<User> USERS = new ArrayList<>();

    static void init() {
        if (USERS.isEmpty()) {
            USERS.add(new User("admin", Crypto.hash("admin"), true));
        }
    }

    static User find(String username) {
        return USERS.stream().filter(u -> u.username.equals(username)).findFirst().orElse(null);
    }

    static void save(User u) {
        User existing = find(u.username);
        if (existing == null) {
            USERS.add(u);
        } else {
            existing.passwordHash = u.passwordHash;
            existing.admin = u.admin;
        }
    }
}

/*************************  ENCRIPTACIÓN  *************************/
class Crypto {
    static String hash(String plain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}

/*************************  MODELOS  *************************/
class User {
    final String username;
    String passwordHash;
    boolean admin;
    final List<GalleryItem> gallery = new ArrayList<>();

    User(String u, String hash, boolean admin) {
        this.username = u;
        this.passwordHash = hash;
        this.admin = admin;
    }
}

class GalleryItem {
    final File file;
    final String description;

    GalleryItem(File f, String d) {
        file = f;
        description = d;
    }
}

/******************************* LOGIN *******************************/
class LoginFrame extends JFrame {
    private final JTextField userField = new JTextField(15);
    private final JPasswordField passField = new JPasswordField(15);

    LoginFrame() {
        super("Login");
        build();
    }

    private void build() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        g.gridx = 0; g.gridy = 0;
        p.add(new JLabel("Usuario:"), g);
        g.gridx = 1;
        p.add(userField, g);
        
        g.gridx = 0; g.gridy = 1;
        p.add(new JLabel("Contraseña:"), g);
        g.gridx = 1;
        p.add(passField, g);
        
        g.gridx = 0; g.gridy = 2; g.gridwidth = 2;
        JButton login = new JButton("Ingresar");
        login.addActionListener(this::onLogin);
        p.add(login, g);

        setContentPane(p);
        pack();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    private void onLogin(ActionEvent e) {
        String u = userField.getText().trim();
        String p = new String(passField.getPassword());
        User user = InMemoryStore.find(u);
        if (user != null && user.passwordHash.equals(Crypto.hash(p))) {
            dispose();
            new MainFrame(this, user).setVisible(true); // Pasamos la instancia actual de LoginFrame
        } else {
            JOptionPane.showMessageDialog(this, "Credenciales incorrectas", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Método para limpiar campos y estados antes de volver a mostrar la ventana
    public void resetFields() {
        userField.setText("");
        passField.setText("");
    }
}

/************************** VENTANA PRINCIPAL **************************/
class MainFrame extends JFrame {
    MainFrame(LoginFrame loginFrame, User user) {
        super("Sistema – " + user.username);
        setLayout(new BorderLayout());

        // Panel superior para la opción de Cerrar Sesión
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton logoutBtn = new JButton("Cerrar Sesión");
        logoutBtn.addActionListener(e -> {
            loginFrame.resetFields(); // Limpia campos y estados
            dispose();                // Oculta/Destruye la ventana principal actual
            loginFrame.setVisible(true); // Regresa a la ventana de inicio de sesión sin finalizar la app
        });
        topPanel.add(logoutBtn);
        add(topPanel, BorderLayout.NORTH);

        // Pestañas de la aplicación
        JTabbedPane tabs = new JTabbedPane();
        tabs.add("Galería", new GalleryPanel(user));
        if (user.admin) {
            tabs.add("Usuarios", new UserAdminPanel());
        }
        add(tabs, BorderLayout.CENTER);

        setSize(800, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }
}

/************************** PANEL GALERÍA **************************/
class GalleryPanel extends JPanel {
    private static final int MAX = 5;
    private final User user;
    // Agregamos un poco de espacio (15px) entre tarjetas para que se vea más ordenado
    private final JPanel thumbs = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 15));

    GalleryPanel(User u) {
        super(new BorderLayout());
        user = u;
        JButton add = new JButton("Añadir imagen");
        add.addActionListener(this::addImage);
        add(add, BorderLayout.NORTH);
        add(new JScrollPane(thumbs), BorderLayout.CENTER);
        refresh();
    }

    private void refresh() {
        thumbs.removeAll();
        for (GalleryItem gi : user.gallery) {
            // Contenedor individual estilo "tarjeta" para cada imagen
            JPanel itemPanel = new JPanel();
            itemPanel.setLayout(new BoxLayout(itemPanel, BoxLayout.Y_AXIS));
            itemPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY, 1),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)
            ));

            // 1. Componente de la imagen
            JLabel imgLabel = makeThumb(gi.file);
            imgLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            imgLabel.setToolTipText(gi.description); // Descripción al pasar el mouse

            // 2. Componente para el NOMBRE de la imagen
            JLabel nameLabel = new JLabel(gi.file.getName());
            nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            nameLabel.setFont(new Font("Arial", Font.BOLD, 12));

            // 3. Componente para la DESCRIPCIÓN de la imagen
            JLabel descLabel = new JLabel(gi.description);
            descLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            descLabel.setFont(new Font("Arial", Font.ITALIC, 11));
            descLabel.setForeground(Color.GRAY);

            // 4. Botón para ELIMINAR la imagen
            JButton deleteBtn = new JButton("Borrar");
            deleteBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
            deleteBtn.setBackground(new Color(220, 53, 69)); // Color rojo sutil
            deleteBtn.setForeground(Color.WHITE);
            deleteBtn.setFocusPainted(false);
            
            // Acción de borrado
            deleteBtn.addActionListener(e -> {
                int confirm = JOptionPane.showConfirmDialog(
                    this, 
                    "¿Estás seguro de que deseas borrar la imagen '" + gi.file.getName() + "'?", 
                    "Confirmar eliminación", 
                    JOptionPane.YES_NO_OPTION
                );
                if (confirm == JOptionPane.YES_OPTION) {
                    user.gallery.remove(gi); // Remueve el elemento de la lista del usuario
                    refresh();               // Redibuja la galería actualizada
                }
            });

            // Ensamblamos todos los componentes en orden vertical
            itemPanel.add(imgLabel);
            itemPanel.add(Box.createVerticalStrut(6));  // Espacio de separación
            itemPanel.add(nameLabel);
            itemPanel.add(Box.createVerticalStrut(2));  // Espacio de separación
            itemPanel.add(descLabel);
            itemPanel.add(Box.createVerticalStrut(8));  // Espacio antes del botón
            itemPanel.add(deleteBtn);

            thumbs.add(itemPanel);
        }
        revalidate();
        repaint();
    }

    private void addImage(ActionEvent e) {
        if (user.gallery.size() >= MAX) {
            JOptionPane.showMessageDialog(this, "Máximo de " + MAX + " imágenes alcanzado");
            return;
        }
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File img = fc.getSelectedFile();
            String desc = JOptionPane.showInputDialog(this, "Descripción de la imagen:");
            if (desc == null) return; // Si el usuario presiona Cancelar, salimos sin hacer nada
            
            // Si la descripción está vacía, le asignamos un texto por defecto
            String finalDesc = desc.trim().isEmpty() ? "Sin descripción" : desc.trim();
            
            user.gallery.add(new GalleryItem(img, finalDesc));
            refresh();
        }
    }

    private JLabel makeThumb(File imgFile) {
        ImageIcon icon = new ImageIcon(imgFile.getAbsolutePath());
        Image scaled = icon.getImage().getScaledInstance(120, 90, Image.SCALE_SMOOTH);
        return new JLabel(new ImageIcon(scaled));
    }
}

/*********************** ADMIN USUARIOS *************************/
class UserAdminPanel extends JPanel {
    private final JList<String> list = new JList<>();

    UserAdminPanel() {
        super(new BorderLayout());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        refreshList();
        add(new JScrollPane(list), BorderLayout.CENTER);

        // Panel de botones
        JPanel btnPanel = new JPanel();
        JButton addBtn = new JButton("Nuevo / Modificar");
        addBtn.addActionListener(e -> addOrEdit());
        
        JButton delBtn = new JButton("Eliminar Seleccionado");
        delBtn.addActionListener(e -> deleteSelectedUser());
        
        btnPanel.add(addBtn);
        btnPanel.add(delBtn);
        add(btnPanel, BorderLayout.SOUTH);
    }

    private void refreshList() {
        List<String> names = InMemoryStore.USERS.stream()
                .map(u -> u.username + (u.admin ? " (admin)" : ""))
                .collect(Collectors.toList());
        list.setListData(names.toArray(new String[0]));
    }

    private void addOrEdit() {
        JPanel p = new JPanel(new GridLayout(0, 2, 4, 4));
        JTextField userField = new JTextField();
        JPasswordField passField = new JPasswordField();
        JCheckBox adminChk = new JCheckBox("Admin");
        p.add(new JLabel("Usuario:")); p.add(userField);
        p.add(new JLabel("Contraseña:")); p.add(passField);
        p.add(new JLabel()); p.add(adminChk);

        int op = JOptionPane.showConfirmDialog(this, p, "Crear / Modificar", JOptionPane.OK_CANCEL_OPTION);
        if (op == JOptionPane.OK_OPTION) {
            String u = userField.getText().trim();
            String pw = new String(passField.getPassword());
            if (u.isEmpty() || pw.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Usuario y contraseña requeridos");
                return;
            }
            InMemoryStore.save(new User(u, Crypto.hash(pw), adminChk.isSelected()));
            refreshList();
        }
    }
    
    private void deleteSelectedUser() {
        String selected = list.getSelectedValue();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Selecciona un usuario para eliminar", "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Limpiamos el texto " (admin)" para tener el username real
        String username = selected.replace(" (admin)", "");
        if (username.equals("admin")) {
            JOptionPane.showMessageDialog(this, "No puedes eliminar al administrador principal", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        int conf = JOptionPane.showConfirmDialog(this, "¿Seguro que deseas eliminar al usuario " + username + "?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf == JOptionPane.YES_OPTION) {
            InMemoryStore.USERS.removeIf(u -> u.username.equals(username));
            refreshList();
        }
    }
}