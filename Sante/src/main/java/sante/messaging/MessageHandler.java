package sante.messaging;

import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Producer géré par Spring ; aucune donnée personnelle dans les messages patients. */
@Component
public class MessageHandler implements DisposableBean {
  private final CachingConnectionFactory connection;
  private final RabbitTemplate template;
  private final RabbitAdmin admin;
  private final String patientQueue;

  public MessageHandler(
      @Value("${rabbitmq.host}") String host,
      @Value("${rabbitmq.port}") int port,
      @Value("${rabbitmq.username}") String username,
      @Value("${rabbitmq.password}") String password,
      @Value("${rabbitmq.virtual-host}") String virtualHost,
      @Value("${rabbitmq.queue}") String patientQueue) {
    if (patientQueue.isBlank() || patientQueue.startsWith("amq."))
      throw new IllegalArgumentException("Nom de file patients invalide.");
    connection = new CachingConnectionFactory(host, port);
    connection.setUsername(username);
    connection.setPassword(password);
    connection.setVirtualHost(virtualHost);
    connection.setConnectionTimeout(5000);
    connection.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
    template = new RabbitTemplate(connection);
    admin = new RabbitAdmin(connection);
    this.patientQueue = patientQueue;
  }

  public String patientQueue() {
    return patientQueue;
  }

  public void send(String queue, Object message) {
    if (queue == null || queue.isBlank()) throw new IllegalArgumentException("File obligatoire");
    admin.declareQueue(new Queue(queue, true, false, false));
    template.invoke(operations -> {
      operations.convertAndSend("", queue, message, outgoing -> {
        outgoing.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        return outgoing;
      });
      operations.waitForConfirmsOrDie(5000);
      return null;
    });
  }

  @Override
  public void destroy() {
    connection.destroy();
  }
}
