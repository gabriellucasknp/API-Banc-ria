package gabrielsoares.apibancaria;

import org.springframework.boot.SpringApplication;

public class TestApibancariaApplication {

	public static void main(String[] args) {
		SpringApplication.from(ApibancariaApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
