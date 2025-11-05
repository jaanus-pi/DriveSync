import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import com.google.api.client.http.FileContent;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.List;

/* class to demonstrate use of Drive files list API */
public class DriveSync {
    /**
     * Application name.
     */
    private static final String APPLICATION_NAME = "DriveSync";
    /**
     * Global instance of the JSON factory.
     */
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    /**
     * Directory to store authorization tokens for this application.
     */
    private static final String TOKENS_DIRECTORY_PATH = "tokens";

    /**
     * Global instance of the scopes required by this quickstart.
     * If modifying these scopes, delete your previously saved tokens/ folder.
     */
    private static final List<String> SCOPES =
            Collections.singletonList(DriveScopes.DRIVE_FILE);
    private static final String CREDENTIALS_FILE_PATH = "/credentials.json";

    /**
     * Creates an authorized Credential object.
     *
     * @param HTTP_TRANSPORT The network HTTP Transport.
     * @return An authorized Credential object.
     * @throws IOException If the credentials.json file cannot be found.
     */
    private static Credential getCredentials(final NetHttpTransport HTTP_TRANSPORT)
            throws IOException {
        // Load client secrets.
        InputStream in = DriveSync.class.getResourceAsStream(CREDENTIALS_FILE_PATH);
        if (in == null) {
            throw new FileNotFoundException("Resource not found: " + CREDENTIALS_FILE_PATH);
        }
        GoogleClientSecrets clientSecrets =
                GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        // Build flow and trigger user authorization request.
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new java.io.File(TOKENS_DIRECTORY_PATH)))
                .setAccessType("offline")
                .build();
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8888).build();
        Credential credential = new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
        //returns an authorized Credential object.
        return credential;
    }

    /**
     * Uploads a file to Google Drive.
     *
     * @param service Drive service instance.
     * @param filePath Path to the file to upload.
     * @param mimeType MIME type of the file.
     * @param parentFolderId Optional parent folder ID. If null, uploads to root.
     * @return The uploaded file's metadata.
     * @throws IOException If an error occurs during upload.
     */
    private static File uploadFile(Drive service, String filePath, String mimeType, String parentFolderId) throws IOException {
        java.io.File fileToUpload = new java.io.File(filePath);

        // File's metadata
        File fileMetadata = new File();
        fileMetadata.setName(fileToUpload.getName());

        // Set parent folder if provided
        if (parentFolderId != null && !parentFolderId.isEmpty()) {
            fileMetadata.setParents(Collections.singletonList(parentFolderId));
        }

        // File's content
        FileContent mediaContent = new FileContent(mimeType, fileToUpload);

        // Upload the file
        File uploadedFile = service.files().create(fileMetadata, mediaContent)
                .setFields("id, name, mimeType, createdTime, parents")
                .execute();

        System.out.println("File uploaded successfully!");
        System.out.println("File ID: " + uploadedFile.getId());
        System.out.println("File Name: " + uploadedFile.getName());
        if (uploadedFile.getParents() != null && !uploadedFile.getParents().isEmpty()) {
            System.out.println("Parent Folder ID: " + uploadedFile.getParents().get(0));
        }

        return uploadedFile;
    }

    /**
     * Creates a folder in Google Drive.
     *
     * @param service Drive service instance.
     * @param folderName Name of the folder to create.
     * @param parentFolderId Optional parent folder ID. If null, creates in root.
     * @return The created folder's metadata.
     * @throws IOException If an error occurs during folder creation.
     */
    private static File createFolder(Drive service, String folderName, String parentFolderId) throws IOException {
        // Folder metadata
        File folderMetadata = new File();
        folderMetadata.setName(folderName);
        folderMetadata.setMimeType("application/vnd.google-apps.folder");

        // Set parent folder if provided
        if (parentFolderId != null && !parentFolderId.isEmpty()) {
            folderMetadata.setParents(Collections.singletonList(parentFolderId));
        }

        // Create the folder
        File folder = service.files().create(folderMetadata)
                .setFields("id, name, mimeType")
                .execute();

        System.out.println("Folder created successfully!");
        System.out.println("Folder ID: " + folder.getId());
        System.out.println("Folder Name: " + folder.getName());

        return folder;
    }

    public static void main(String... args) throws IOException, GeneralSecurityException {
        // Build a new authorized API client service.
        final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();
        Drive service = new Drive.Builder(HTTP_TRANSPORT, JSON_FACTORY, getCredentials(HTTP_TRANSPORT))
                .setApplicationName(APPLICATION_NAME)
                .build();

        // Check if user wants to create a folder or upload a file
        if (args.length > 0 && args[0].equals("--create-folder")) {
            // Create folder mode
            if (args.length < 2) {
                System.out.println("Error: Folder name required");
                System.out.println("Usage: ./gradlew run --args=\"--create-folder <folder-name> [parent-folder-id]\"");
                return;
            }
            String folderName = args[1];
            String parentFolderId = args.length > 2 ? args[2] : null;

            System.out.println("Creating folder: " + folderName);
            if (parentFolderId != null) {
                System.out.println("In parent folder ID: " + parentFolderId);
            }
            createFolder(service, folderName, parentFolderId);
        } else if (args.length > 0) {
            // Upload file mode
            String filePath = args[0];
            String mimeType = args.length > 1 ? args[1] : "text/plain";
            String parentFolderId = args.length > 2 ? args[2] : null;

            System.out.println("Uploading file: " + filePath);
            if (parentFolderId != null) {
                System.out.println("To folder ID: " + parentFolderId);
            }
            uploadFile(service, filePath, mimeType, parentFolderId);
        } else {
            // List files mode
            System.out.println("Usage:");
            System.out.println("  Upload file: ./gradlew run --args=\"<file-path> [mime-type] [parent-folder-id]\"");
            System.out.println("  Create folder: ./gradlew run --args=\"--create-folder <folder-name> [parent-folder-id]\"");
            System.out.println("\nExamples:");
            System.out.println("  ./gradlew run --args=\"test.txt text/plain\"");
            System.out.println("  ./gradlew run --args=\"test.txt text/plain 1A2B3C4D5E6F7G8H\"");
            System.out.println("  ./gradlew run --args=\"--create-folder MyNewFolder\"");
            System.out.println("  ./gradlew run --args=\"--create-folder MyNewFolder 1A2B3C4D5E6F7G8H\"");
            System.out.println("\nListing existing files and folders...\n");

            // Print the names and IDs for up to 10 files and folders.
            FileList result = service.files().list()
                    .setPageSize(10)
                    .setFields("nextPageToken, files(id, name, mimeType)")
                    .execute();
            List<File> files = result.getFiles();
            if (files == null || files.isEmpty()) {
                System.out.println("No files found.");
            } else {
                System.out.println("Files and Folders:");
                for (File file : files) {
                    String type = file.getMimeType().equals("application/vnd.google-apps.folder") ? "[FOLDER]" : "[FILE]";
                    System.out.printf("%s %s (ID: %s)\n", type, file.getName(), file.getId());
                }
            }
        }
    }
}