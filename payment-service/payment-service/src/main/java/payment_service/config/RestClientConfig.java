
package payment_service.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    // Normal RestClient builder.
    // Eureka's internal HTTP communication must use this builder.
    @Bean
    @Primary
    public RestClient.Builder normalRestClientBuilder() {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));

        return RestClient.builder()
                .requestFactory(factory);
    }

    // Load-balanced builder used only for Account Service calls.
    @Bean
    @LoadBalanced
    @Qualifier("accountLoadBalancedRestClientBuilder")
    public RestClient.Builder accountLoadBalancedRestClientBuilder() {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));

        return RestClient.builder()
                .requestFactory(factory);
    }

    // Account Service client
    @Bean
    public RestClient accountRestClient(
            @Qualifier("accountLoadBalancedRestClientBuilder")
            RestClient.Builder builder) {

        return builder
                .baseUrl("http://account-service")
                .build();
    }
}
