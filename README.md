# 🏦 SmartBank – Online Banking Application

A full-stack banking application built using **Java, JDBC, Oracle Database, HTML, CSS, and JavaScript**. SmartBank provides a web-based banking interface with customer registration, login, account management, and banking operations.

## 📌 Project Overview

SmartBank is a web-based banking application designed to demonstrate full-stack development using Java and Oracle Database. It combines a Java backend with a responsive frontend to provide a simple banking experience.

## ✨ Key Features

- Customer registration and login
- Account-based authentication
- Banking dashboard
- Customer profile interface
- Money transfer interface
- Admin login
- Oracle Database connectivity
- Java-based backend and web server

## 🛠️ Technology Stack

| Technology | Purpose |
|---|---|
| Java | Backend development |
| JDBC | Database connectivity |
| Oracle Database | Data storage |
| HTML5 | Web page structure |
| CSS3 | Styling and layout |
| JavaScript | Frontend functionality |
| VS Code | Development environment |
| Git & GitHub | Version control |

## 📸 Application Screenshots

### 1. Login Page
![SmartBank Login](screenshots/loginpage.png)

### 2. Home Dashboard
![SmartBank Dashboard](screenshots/dashboardpage.png)

### 3. Customer Profile
![SmartBank Profile](screenshots/profilepage.png)

### 4. Money Transfer
![SmartBank Transfer](screenshots/transferpage.png)

## 📂 Project Structure

```text
SmartBank/
│
├── src/
│   └── com/smartbank/
│       ├── web/
│       ├── dao/
│       └── util/
│
├── sql/
│   └── smartbank_setup.sql
│
├── web/
│   ├── index.html
│   ├── css/
│   └── js/
│
├── screenshots/
│   ├── login.png
│   ├── dashboard.png
│   ├── profile.png
│   └── transfer.png
│
├── README.md
├── .gitignore
└── run.bat
```

## ⚙️ Installation and Setup

### Prerequisites

- Java Development Kit (JDK)
- Oracle Database
- Oracle SQL Developer
- Oracle JDBC Driver
- Visual Studio Code
- Java Extension Pack for VS Code

### Steps to Run

**1. Clone the repository**

```bash
git clone https://github.com/mrunal-sonawane-dev/SmartBank.git
```

**2. Open the project**

Open the SmartBank folder in Visual Studio Code.

**3. Configure the database**

Execute the SQL setup script in Oracle SQL Developer:

```text
sql/smartbank_setup.sql
```

**4. Configure JDBC**

Place the Oracle JDBC driver JAR inside the project's `lib` folder.

**5. Configure database connection**

Update the database connection settings in:

```text
src/com/smartbank/util/DBUtil.java
```

**6. Run the application**

Install the Java Extension Pack, open the project in VS Code, and select the **SmartBank Web** launch configuration.

**7. Open the application**

Visit:

```text
http://localhost:8080
```

## 🎯 Learning Outcomes

- Practical implementation of Java backend development
- Understanding JDBC and Oracle database connectivity
- Building a web interface using HTML, CSS, and JavaScript
- Understanding client-server communication
- Organizing a full-stack Java project
- Using Git and GitHub for version control

## 👨‍💻 Developer

**Mrunal N Sonawane**

GitHub: [mrunal-sonawane-dev](https://github.com/mrunal-sonawane-dev)

---

⭐ If you find this project interesting, consider giving the repository a star.

**SmartBank – Learning, Building, and Banking Through Technology.**