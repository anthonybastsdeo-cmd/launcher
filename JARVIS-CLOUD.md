# Jarvis — 1.42.2

GPT-OSS 120B e Qwen 3.8 27B são opções remotas de pesos abertos via Hugging Face Inference Providers; não são modelos treinados nem hospedados pelo AURA OS. Preserva os modelos locais anteriores e adiciona SmolLM2 360M e Qwen3 0.6B como downloads opcionais. A interface envia texto e até oito mensagens anteriores somente ao usar o modelo remoto. O token é compartilhado entre os dois modelos remotos, armazenado com AES-GCM e Android Keystore, e não deve ser publicado. O serviço pode ter custos próprios e requisitos de idade e elegibilidade; não autorize gastos sem o responsável. Nenhum token ou peso novo é embutido no APK.

Validação local: 18 verificações de catálogo cloud e 13 de catálogo local aprovadas; script de testes com saída zero. A simulação de conversas existente contém falhas diagnósticas. Compilação Android, teste de dispositivo e chamadas reais aos provedores não foram executados localmente.

Referências: https://huggingface.co/openai/gpt-oss-120b ; https://huggingface.co/Qwen/Qwen3.8-27B ; https://huggingface.co/docs/inference-providers/en/tasks/chat-completion
