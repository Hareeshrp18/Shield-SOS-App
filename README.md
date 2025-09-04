# Shield2 - Emergency SOS Android App

A comprehensive emergency SOS application with advanced features for personal safety and emergency response.

## 🚨 Features

### Core SOS Functionality
- **Emergency SOS Trigger**: Double-press power button or ESP32 button to trigger SOS
- **Automatic Emergency Response**: Sends SMS to all emergency contacts with location
- **Emergency Call**: Automatically calls the primary emergency contact
- **Location Sharing**: Includes GPS coordinates in emergency messages

### SOS Sound Management
- **Preloaded Sounds**: Choose from siren, whistle, alarm, beep, or chime
- **Custom Sound Upload**: Upload your own MP3/WAV files from device storage
- **Maximum Volume Playback**: Plays at full volume even when phone is on silent/vibrate
- **Background Playback**: Continues playing even if app is minimized or screen is locked
- **Sound Persistence**: Selected sound is saved and persists across app restarts

### Password-Protected Stop Function
- **Secure Stop**: Password required to stop SOS alarm
- **Default Password**: 1234 (configurable in code)
- **Continuous Playback**: If password is incorrect, alarm continues playing
- **Multiple Stop Methods**: Stop button in app or tap notification

### User Profile Management
- **Profile Details**: View and edit username, email, and mobile number
- **Firebase Integration**: All data stored securely in Firebase
- **Real-time Updates**: Changes instantly sync between UI and database
- **User Authentication**: Secure login/logout with Firebase Auth

### Emergency Contact Management
- **Contact Storage**: Add, edit, and delete emergency contacts
- **Firebase Integration**: Contacts stored under user account
- **Phone Validation**: Ensures valid phone number format
- **Contact Requirement**: At least one contact required before SOS triggers

### Technical Features
- **Foreground Service**: Ensures SOS continues in background
- **Material Design**: Modern, responsive UI following Android guidelines
- **Error Handling**: Comprehensive validation and user feedback
- **Modular Architecture**: Clean separation of concerns

## 🛠️ Technical Requirements

- **Android Version**: Android 8.0 (API 26) and above
- **Dependencies**: Firebase, Coroutines, Material Design
- **Permissions**: Location, SMS, Phone, Storage (for custom sounds)

## 📱 How to Use

### Setting Up Emergency Contacts
1. Open the app and go to Settings
2. Navigate to Contact Management
3. Add emergency contacts with valid phone numbers
4. Ensure at least one contact is saved

### Changing SOS Sound
1. Go to Settings → SOS Sound Management
2. Choose from preloaded sounds or upload custom file
3. Preview the sound before saving
4. Selected sound becomes the default SOS alert

### Triggering SOS
1. **Power Button Method**: Double-press the power button
2. **ESP32 Method**: Press the connected ESP32 button
3. **App Method**: Press the SOS button in the app

### Stopping SOS Alarm
1. **With Password**: Enter the correct password (default: 1234)
2. **Stop Button**: Use the Stop button in the main app
3. **Notification**: Tap the ongoing notification and enter password

## 🔧 Configuration

### Default Password
The default password for stopping SOS is "1234". To change this:
1. Open `MainActivity.kt`
2. Modify the `verifyPassword()` method
3. Update the password logic as needed

### Custom Sound Files
- Supported formats: MP3, WAV
- File size: Recommended under 10MB
- Storage location: Any accessible location on device

## 🏗️ Architecture

### Components
- **Activities**: MainActivity, SettingsActivity
- **Services**: SOSService (Foreground Service)
- **ViewModels**: MainViewModel, SettingsViewModel
- **Database**: Firebase Firestore for cloud storage
- **Firebase**: Authentication and Firestore for cloud storage

### Key Classes
- `SOSService`: Handles SOS triggering and background playback
- `SettingsViewModel`: Manages user profile and SOS sound settings
- `MainViewModel`: Handles SOS countdown and triggering
- `ContactRepository`: Manages emergency contact operations

## 🚀 Building and Running

1. **Clone the repository**
   ```bash
   git clone <repository-url>
   cd Shield2
   ```

2. **Configure Firebase**
   - Add your `google-services.json` file to the `app/` directory
   - Configure Firebase project in Firebase Console

3. **Build the project**
   ```bash
   ./gradlew clean assembleDebug
   ```

4. **Install on device**
   ```bash
   ./gradlew installDebug
   ```

## 🔒 Security Features

- **Password Protection**: SOS can only be stopped with correct password
- **Firebase Authentication**: Secure user login and data storage
- **Permission Management**: Proper Android permission handling
- **Background Service Security**: Foreground service with user notification

## 📋 Permissions

The app requires the following permissions:
- `ACCESS_FINE_LOCATION`: For GPS coordinates in emergency messages
- `SEND_SMS`: For sending emergency SMS to contacts
- `CALL_PHONE`: For making emergency calls
- `READ_EXTERNAL_STORAGE`: For accessing custom sound files
- `FOREGROUND_SERVICE`: For continuous SOS playback

## 🐛 Troubleshooting

### Common Issues
1. **SOS Sound Not Playing**: Check if custom sound file is accessible
2. **Contacts Not Saving**: Verify Firebase connection and permissions
3. **Location Not Working**: Ensure location permission is granted
4. **Service Not Starting**: Check if battery optimization is disabled

### Build Issues
- Ensure all dependencies are properly synced
- Check Firebase configuration
- Verify Android SDK version compatibility

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Test thoroughly
5. Submit a pull request

## 📞 Support

For support and questions, please open an issue in the repository or contact the development team.

---

**⚠️ Important**: This app is designed for emergency situations. Always ensure emergency contacts are up-to-date and test the app regularly to ensure it works when needed.

