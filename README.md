LAN File Transfer Application

A Java-based application that allows users to transfer files between devices connected to the same Wi-Fi network (LAN).

Features

* File Upload: Transfer files from an iPhone or other devices to your MacBook.
* File Listing: View all received files with their names and sizes.
* File Download: Download received files to connected devices.
* File Delete: Delete unwanted files from the received files folder.
* Upload Progress: Track file upload progress in real time.
* Responsive Interface: Simple, clean and user-friendly web interface.

Technologies Used

* Java
* Apache Maven
* Java HTTP Server (com.sun.net.httpserver)
* HTML5
* CSS3
* JavaScript

Project Structure

lan-file-transfer-application/
│
├── src/
│   ├── main/
│   │   └── java/
│   │       └── com/
│   │           └── example/
│   │               └── App.java
│   │
│   └── test/
│       └── java/
│           └── com/
│               └── example/
│                   └── AppTest.java
│
├── pom.xml
└── README.md

Requirements

* Java 17 or higher
* Apache Maven
* Two or more devices connected to the same Wi-Fi network

Installation and Setup

1. Clone the Repository

git clone https://github.com/SiddhiMaheshwari696/lan-file-transfer-application.git

2. Navigate to the Project Directory

cd lan-file-transfer-application

3. Compile the Project

mvn clean compile

4. Run the Application

mvn exec:java -Dexec.mainClass="com.example.App"

5. Access the Application

Find your computer’s local IP address and open the following address:

http://YOUR_LOCAL_IP:5051

Open this address on another device connected to the same Wi-Fi network.

File Storage

All uploaded files are stored locally in:

~/Downloads/ReceivedFiles/

How It Works

1. Start the application on your computer.
2. Connect your computer and mobile device to the same Wi-Fi network.
3. Open the application’s local IP address in your mobile browser.
4. Select and upload files.
5. View, download or delete received files through the web interface.

Security Note

This application is designed for trusted private local networks. It currently does not include authentication or HTTPS. Avoid using it on public or untrusted Wi-Fi networks.

Future Improvements

* User authentication
* Detailed file transfer history
* Enhanced file management
* Improved security

Author

Siddhi Maheshwari

B.Tech Computer Science Engineering

GitHub: SiddhiMaheshwari696