/*
 * ESP32 SOS Emergency Button Example
 * 
 * This example demonstrates how to send SOS signals to the Shield Android app
 * via Bluetooth Serial communication.
 * 
 * Hardware Requirements:
 * - ESP32 development board
 * - Push button (connected to GPIO 2)
 * - LED indicator (connected to GPIO 4, optional)
 * 
 * Connections:
 * - Button: One terminal to GPIO 2, other terminal to GND
 * - LED: Anode to GPIO 4, Cathode to GND (with 220Ω resistor)
 * 
 * Usage:
 * 1. Upload this code to your ESP32
 * 2. Pair ESP32 with your Android device
 * 3. Connect to ESP32 from the Shield app
 * 4. Press the button to send SOS signal
 */

#include "BluetoothSerial.h"

// Check if Bluetooth is available
#if !defined(CONFIG_BT_ENABLED) || !defined(CONFIG_BLUEDROID_ENABLED)
#error Bluetooth is not enabled! Please run `make menuconfig` to enable it
#endif

BluetoothSerial SerialBT;

// Pin definitions
const int BUTTON_PIN = 2;
const int LED_PIN = 4;

// Button state variables
int lastButtonState = HIGH;
int buttonState;
unsigned long lastDebounceTime = 0;
unsigned long debounceDelay = 50;

// SOS signal variables
bool sosTriggered = false;
unsigned long sosStartTime = 0;
const unsigned long SOS_DURATION = 10000; // 10 seconds

void setup() {
  Serial.begin(115200);
  
  // Initialize pins
  pinMode(BUTTON_PIN, INPUT_PULLUP);
  pinMode(LED_PIN, OUTPUT);
  
  // Initialize Bluetooth
  SerialBT.begin("ESP32_SOS_Device"); // Bluetooth device name
  Serial.println("ESP32 SOS Device Ready!");
  Serial.println("Bluetooth device name: ESP32_SOS_Device");
  Serial.println("Pair this device with your Android phone");
  
  // Turn off LED initially
  digitalWrite(LED_PIN, LOW);
}

void loop() {
  // Read button state
  int reading = digitalRead(BUTTON_PIN);
  
  // Button debouncing
  if (reading != lastButtonState) {
    lastDebounceTime = millis();
  }
  
  if ((millis() - lastDebounceTime) > debounceDelay) {
    if (reading != buttonState) {
      buttonState = reading;
      
      // Button pressed (LOW because of INPUT_PULLUP)
      if (buttonState == LOW) {
        if (!sosTriggered) {
          triggerSOS();
        }
      }
    }
  }
  
  lastButtonState = reading;
  
  // Handle SOS duration
  if (sosTriggered && (millis() - sosStartTime > SOS_DURATION)) {
    stopSOS();
  }
  
  // Blink LED if SOS is active
  if (sosTriggered) {
    digitalWrite(LED_PIN, (millis() / 500) % 2); // Blink every 500ms
  }
  
  delay(10);
}

void triggerSOS() {
  sosTriggered = true;
  sosStartTime = millis();
  
  // Send SOS signal via Bluetooth
  SerialBT.println("SOS");
  Serial.println("SOS signal sent!");
  
  // Also send via Serial for debugging
  Serial.println("Emergency SOS triggered!");
}

void stopSOS() {
  sosTriggered = false;
  digitalWrite(LED_PIN, LOW);
  Serial.println("SOS stopped");
}

// Optional: Handle incoming Bluetooth messages
void checkBluetoothMessages() {
  if (SerialBT.available()) {
    String message = SerialBT.readStringUntil('\n');
    message.trim();
    
    Serial.print("Received: ");
    Serial.println(message);
    
    // Handle different commands
    if (message.equals("STATUS")) {
      SerialBT.println("ESP32_SOS_Device:OK");
    } else if (message.equals("STOP_SOS")) {
      stopSOS();
    }
  }
} 