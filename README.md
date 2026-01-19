# Email Service (Spring Boot)

A Java Spring Boot microservice responsible for handling asynchronous email sending. The service receives email requests from Kafka, persists them in Elasticsearch as documents, attempts SMTP delivery, and includes automatic retry logic for failed attempts.

## Architecture

- **Message Broker**: Apache Kafka (receives email requests from Book Service)
- **Database**: Elasticsearch (stores email records with status tracking)
- **Visualization**: Kibana (UI for viewing email history)
- **SMTP Client**: JavaMailSender (handles actual email delivery)
- **Retry Mechanism**: Scheduled task runs every 5 minutes to retry failed emails (up to 3 attempts)

## Key Components

- **EmailListener**: Kafka consumer listening to `email-requests` topic
- **EmailSenderService**: Manages email sending via SMTP and updates status in Elasticsearch
- **EmailEntity**: Document structure stored in Elasticsearch index `notifications-2026`
- **RetryScheduler**: Scheduled task (every 5 minutes) that retries emails with status ERROR
- **EmailRepository**: Elasticsearch repository for document persistence

## Prerequisites

- Docker and Docker Compose
- Maven (for local testing)
- SMTP credentials (Gmail or any SMTP server)

## Setup and Running

### 1. Configure Environment Variables

Create `.env` file in the email-service directory:

```env
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your-email@gmail.com
MAIL_PASSWORD=your-app-password
```

Note: For Gmail, use an App Password, not your regular account password.

### 2. Run with Docker Compose

Navigate to the email-service directory and run:

```bash
docker-compose up -d
```

This starts:
- Zookeeper (coordinator for Kafka)
- Kafka (message broker on port 9092)
- Elasticsearch (document store on port 9200)
- Kibana (UI on port 5601)
- Email Service (Spring Boot app on port 8080)

### 3. Verify Services

```bash
docker-compose ps
```

All services should show status "Up".

## How Messages Flow

1. **Book Service** creates a record and sends notification via Kafka:
   ```json
   {
     "subject": "New Book Added: War and Peace",
     "content": "A new book has been added to the library",
     "recipients": ["user@example.com"]
   }
   ```

2. **Email Service** listens on `email-requests` topic:
   - Receives the message from Kafka
   - Saves to Elasticsearch with status PENDING
   - Attempts SMTP delivery

3. **Status Updates**:
   - Success: status = SENT, delayTime recorded
   - Failure: status = ERROR, errorMessage contains exception details

4. **Automatic Retry**:
   - Scheduler runs every 5 minutes
   - Finds all ERROR records with attempts < 3
   - Retries sending and updates status/attempt count

## Checking Email Status

### Via Elasticsearch (Postman/REST Client)

```
GET http://localhost:9200/notifications-2026/_search
```

Body:
```json
{
  "query": { "match_all": {} },
  "size": 10,
  "_source": ["subject", "status", "recipients", "errorMessage", "attempts", "timestamp"]
}
```

Returns all emails with full details.

### Via Kibana

1. Open http://localhost:5601
2. Navigate to Stack Management > Index Management
3. View `notifications-2026` index with 6 documents

## Document Structure

Each email in Elasticsearch contains:

| Field | Type | Description |
|-------|------|-------------|
| subject | text | Email subject line |
| content | text | HTML/plain text body |
| recipients | nested | Array of {email: string} objects |
| status | keyword | PENDING, SENT, ERROR, or PERMANENT_FAILURE |
| timestamp | date | When email was received from Kafka |
| delayTime | long | Milliseconds from receipt to send |
| attempts | integer | Number of send attempts |
| lastAttemptTime | date | Timestamp of last retry attempt |
| errorMessage | text | Exception message if failed |

## Testing

### Running Unit/Integration Tests

```bash
mvn test
```

Tests include mocking JavaMailSender for both success and failure scenarios.

### Manual Testing

1. Create a book via Book Service API (triggers email via Kafka)
2. Check Elasticsearch for new document with status SENT
3. Verify email arrives in inbox

If status is ERROR, check `errorMessage` field for SMTP error details.

## Troubleshooting

### Emails Not Sending (Status: ERROR)

Check `errorMessage` in Elasticsearch:
- **SMTPAuthenticationException**: Invalid MAIL_USERNAME or MAIL_PASSWORD
- **SMTPSendFailedException**: SMTP server rejected recipient or message format
- **MailConnectException**: Cannot reach SMTP host/port

### Verify Kafka Connection

```bash
docker-compose logs email-service | grep -i kafka
```

Should show successful subscription to `email-requests` topic.

### Verify Elasticsearch Connection

```bash
curl http://localhost:9200/notifications-2026/_doc/_count
```

Should return document count.

## Scheduler Configuration

Default retry interval: 300,000 milliseconds (5 minutes)

To change, update in `application.properties`:
```properties
app.retry.delay=600000
```

Or via environment variable:
```bash
APP_RETRY_DELAY=600000
```

## Integration with Book Service

When Book Service creates a new book, it publishes an email notification:

```java
EmailRequestMessage message = EmailRequestMessage.builder()
    .subject("New Book Added: " + book.getTitle())
    .content("A new book has been added to the library: " + book.getTitle())
    .recipients(new String[]{"admin@profitsoft.ua"})
    .build();

emailKafkaProducer.sendEmailRequest(message);
```

Email Service automatically processes this message.

## Port Mappings

| Service | Internal Port | External Port |
|---------|---------------|---------------|
| Kafka | 9092 | 9092 |
| Elasticsearch | 9200 | 9200 |
| Kibana | 5601 | 5601 |
| Email Service | 8080 | 8080 |

## Building Docker Image

```bash
mvn -DskipTests package
docker-compose build email-service
```

## Logs

View real-time logs:

```bash
docker-compose logs email-service -f
```

Look for:
- "Receive event from Kafka: [subject]" - message received
- "Email sent successfully for: [recipient]" - successful send
- "Failed to send email" - failed attempt with exception

## Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| SPRING_KAFKA_BOOTSTRAP_SERVERS | kafka:9092 | Kafka broker address |
| SPRING_ELASTICSEARCH_REST_URIS | http://elasticsearch:9200 | Elasticsearch endpoint |
| MAIL_HOST | smtp.gmail.com | SMTP server host |
| MAIL_PORT | 587 | SMTP server port |
| MAIL_USERNAME | - | Email account (required) |
| MAIL_PASSWORD | - | Email password/token (required) |
| APP_RETRY_DELAY | 300000 | Milliseconds between retry attempts |

## References

- Lecture notes: Message Brokers (Kafka/RabbitMQ)
- Lecture notes: Elasticsearch and Kibana
- Spring Mail documentation
- Kafka Java Client documentation
