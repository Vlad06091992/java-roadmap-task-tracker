import { Module } from '@nestjs/common';
import { AppController } from './app.controller';
import { SummarizationService } from './summarization.service';
import { ConfigModule } from '@nestjs/config';
import { KafkaModule } from './kafka/kafka.module';
import { SummarizationConsumerService } from './summarization.consumer';
import { MetricsModule } from './metrics/metrics.module';

@Module({
  imports: [
    ConfigModule.forRoot({ isGlobal: true }),
    KafkaModule,
    MetricsModule,
  ],
  controllers: [AppController],
  providers: [SummarizationConsumerService, SummarizationService],
})
export class AppModule {}
