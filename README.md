# 🧅 Onion Routing Network Simulator

An educational Java simulation of anonymous communication using onion routing — inspired by the Tor network.

---

## 📌 What Is Onion Routing?

Onion routing enables anonymous communication by wrapping messages in multiple layers of encryption.

### How it works:
1. The client selects a random path of relay nodes (a "circuit")
2. The message is encrypted multiple times (like layers of an onion)
3. Each relay:
   - Decrypts one layer
   - Reads the next hop
   - Forwards the packet

### Result:
- First relay → knows sender, not destination  
- Middle relays → know neither  
- Exit node → knows destination, not sender  

---

## 🏗️ Architecture

```
[CLIENT]
   │
   ▼
[RelayNode1 :5001]
   ▼
[RelayNode2 :5002]
   ▼
[RelayNode3 :5003]
   ▼
[ExitNode :6000]
   ▼
[Receiver :7000]
```

---

## 📦 Project Structure

```
OnionRoutingNetworkSimulator/
├── pom.xml
├── README.md
├── run_instructions.md
└── src/main/java/com/sid/onionnetwork/
    ├── client/
    ├── node/
    ├── crypto/
    ├── routing/
    ├── network/
    ├── monitoring/
    ├── config/
    ├── receiver/
    └── utils/
```

---

## ⚙️ Features

- AES-CBC layered encryption  
- Multi-hop packet routing  
- Node-level knowledge isolation  
- Concurrent packet handling  
- Observer pattern monitoring  
- TCP-based packet transport  

---

## 🔐 Encryption Details

- Algorithm: AES  
- Mode: CBC  
- Padding: PKCS5  
- Key Size: 128-bit  
- IV: Random 16-byte  

### Example Layering:
```
Hello!
↓ encrypt (Exit Node)
↓ encrypt (Relay 3)
↓ encrypt (Relay 2)
↓ encrypt (Relay 1)
→ Final onion packet
```

---

## 🛠️ Prerequisites

- Java 17+
- Maven 3.8+

Check:
```
java -version
mvn -version
```

---

## 🔨 Build

```
mvn clean package
```

Output:
```
target/onion-network-simulator-1.0.0-jar-with-dependencies.jar
```

---

## 🚀 Running the Simulation

### ✅ Option A: All-in-One Demo (Recommended)

```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.utils.SimulationLauncher
```

Custom message:
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.utils.SimulationLauncher "My secret message"
```

---

### 🧪 Option B: Multi-Terminal Mode

Open **6 terminals**.

#### Terminal 1 — Receiver
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.receiver.Receiver 7000
```

#### Terminal 2 — Exit Node
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.node.ExitNode 6000 ExitNode
```

#### Terminal 3 — Relay Node 1
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.node.RelayNode 5001 RelayNode1
```

#### Terminal 4 — Relay Node 2
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.node.RelayNode 5002 RelayNode2
```

#### Terminal 5 — Relay Node 3
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.node.RelayNode 5003 RelayNode3
```

#### Terminal 6 — Client (Run LAST)
```
java -cp target/onion-network-simulator-1.0.0-jar-with-dependencies.jar \
com.sid.onionnetwork.client.Client "Hello anonymous world!"
```

---

## 👀 What to Observe

### 🔍 Knowledge Isolation
Each node:
- Knows only adjacent nodes  
- Cannot identify sender or final receiver  

### 🔓 Layered Decryption
```
Layer 3 → Layer 2 → Layer 1 → Plaintext
```

### 🎭 Anonymity
Receiver sees:
- Exit node IP, not client IP  

### 🔀 Random Routing
Each run uses a different relay path.

---

## ⚠️ Troubleshooting

### Connection refused
Start all nodes before running the client  

### No decryption key found
Use SimulationLauncher for single-JVM mode  

### Port already in use
```
# macOS/Linux
lsof -i :<port>
kill -9 <PID>

# Windows
netstat -ano | findstr :<port>
taskkill /PID <PID> /F
```

### Build fails
```
mvn clean package -e
```

---

## 🔁 Multiple Messages

```
java -cp target/*.jar com.sid.onionnetwork.client.Client "First message"
java -cp target/*.jar com.sid.onionnetwork.client.Client "Second message"
```

---

## 📚 Educational Value

- Onion routing fundamentals  
- Layered encryption  
- Distributed systems concepts  
- Network anonymity  

---

## 🔬 Simplifications vs Real Tor

| Feature | This Project | Real Tor |
|--------|-------------|----------|
| Key Exchange | Shared keys | Diffie-Hellman |
| Nodes | 3 relays | 6000+ |
| Routing | Random | Weighted |
| Encryption | AES-CBC | TLS + AES |
| Directory | Static | Distributed |

---

## 📄 License

MIT License — free for educational use.
